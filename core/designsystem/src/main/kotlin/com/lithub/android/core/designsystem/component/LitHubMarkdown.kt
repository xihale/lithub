package com.lithub.android.core.designsystem.component

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubInlineCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.designsystem.theme.LocalCodeWordWrapDefault
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.scrollToItemRespectingMotion
import com.lithub.android.core.model.GitHubEmoji
import com.mikepenz.markdown.coil3.Coil3ImageTransformerImpl
import com.mikepenz.markdown.compose.components.CurrentComponentsBridge
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownParagraph
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.DefaultMarkdownAnimation
import com.mikepenz.markdown.model.ImageData
import com.mikepenz.markdown.model.ImageTransformer
import com.mikepenz.markdown.model.ImageWidth
import com.mikepenz.markdown.model.MarkdownAnimations
import com.mikepenz.markdown.model.PlaceholderConfig
import com.mikepenz.markdown.model.markdownDimens
import com.mikepenz.markdown.model.rememberMarkdownState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.getTextInNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import coil3.size.Size as CoilSize
import com.mikepenz.markdown.model.State as MarkdownParseState

private const val USER_MENTION_SCHEME = "lithub-user://"
private const val USER_CONTENT_ANCHOR_PREFIX = "user-content-"
private const val ANCHOR_SENTINEL_START = "\uE000LITHUB_ANCHOR:"
private const val ANCHOR_SENTINEL_END = "\uE001"
private const val ASYNC_MARKDOWN_PARSE_THRESHOLD = 2_048
private const val MAX_MARKDOWN_CACHE_ENTRIES = 48
private const val MAX_MARKDOWN_AST_CACHE_ENTRIES = 96
private const val BLANK_LINE_SECTION_SPLIT_THRESHOLD = 1_000
private const val BULLET_SECTION_SPLIT_THRESHOLD = 4_500
private const val FALLBACK_SECTION_SPLIT_THRESHOLD = 6_000
private val NoOpMarkdownAnimations: MarkdownAnimations =
    DefaultMarkdownAnimation(animateTextSize = { this })
private val CopyButtonShape = RoundedCornerShape(0.dp)
private val NestedCodeBlockShape = RoundedCornerShape(0.dp)
private val TableScreenshotShape = RoundedCornerShape(0.dp)
private val TableBadgeShape = RoundedCornerShape(0.dp)

private data class MarkdownCacheKey(
    val markdown: String,
    val baseRawImageUrl: String?,
    val baseWebUrl: String?,
    val repoRootRawImageUrl: String?,
    val repoRootWebUrl: String?,
    val isDark: Boolean,
    val webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
)

private val markdownCacheLock = Any()
private val markdownSectionsCache =
    object : LinkedHashMap<MarkdownCacheKey, List<MarkdownSection>>(
        MAX_MARKDOWN_CACHE_ENTRIES,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<MarkdownCacheKey, List<MarkdownSection>>?,
        ): Boolean = size > MAX_MARKDOWN_CACHE_ENTRIES
    }

private fun getCachedMarkdownSections(key: MarkdownCacheKey): List<MarkdownSection>? =
    synchronized(markdownCacheLock) { markdownSectionsCache[key] }

private fun putCachedMarkdownSections(
    key: MarkdownCacheKey,
    sections: List<MarkdownSection>,
) {
    synchronized(markdownCacheLock) { markdownSectionsCache[key] = sections }
}

private val markdownAstCacheLock = Any()
private val markdownAstStateCache =
    object : LinkedHashMap<String, MarkdownParseState.Success>(
        MAX_MARKDOWN_AST_CACHE_ENTRIES,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MarkdownParseState.Success>?): Boolean =
            size > MAX_MARKDOWN_AST_CACHE_ENTRIES
    }

private fun getCachedMarkdownAstState(content: String): MarkdownParseState.Success? =
    synchronized(markdownAstCacheLock) { markdownAstStateCache[content] }

private fun putCachedMarkdownAstState(
    content: String,
    state: MarkdownParseState.Success,
) {
    synchronized(markdownAstCacheLock) { markdownAstStateCache[content] = state }
}

enum class GitHubAlertType(
    val label: String,
    @param:androidx.annotation.StringRes val labelRes: Int,
) {
    NOTE("Note", com.lithub.android.core.designsystem.R.string.designsystem_markdown_alert_note),
    TIP("Tip", com.lithub.android.core.designsystem.R.string.designsystem_markdown_alert_tip),
    IMPORTANT("Important", com.lithub.android.core.designsystem.R.string.designsystem_markdown_alert_important),
    WARNING("Warning", com.lithub.android.core.designsystem.R.string.designsystem_markdown_alert_warning),
    CAUTION("Caution", com.lithub.android.core.designsystem.R.string.designsystem_markdown_alert_caution),
}

@Immutable
sealed interface MarkdownSection {
    val checkboxStartIndex: Int
    val anchorIds: List<String>

    @Immutable
    data class Content(
        val markdown: String,
        override val checkboxStartIndex: Int = 0,
        override val anchorIds: List<String> = emptyList(),
    ) : MarkdownSection

    @Immutable
    data class Alert(
        val type: GitHubAlertType,
        val body: String,
        override val checkboxStartIndex: Int = 0,
        override val anchorIds: List<String> = emptyList(),
    ) : MarkdownSection

    @Immutable
    data class Details(
        val summary: String,
        val body: String,
        val initiallyOpen: Boolean = false,
        val summaryIcons: List<String> = emptyList(),
        val bodySections: List<MarkdownSection> = emptyList(),
        val summaryMarkdown: String = summary,
        override val checkboxStartIndex: Int = 0,
        override val anchorIds: List<String> = emptyList(),
    ) : MarkdownSection
}

/**
 * Preprocesses GitHub Flavored Markdown (relative raw/blob URLs, `#gh-dark/light-mode-only`,
 * `<picture>`, `<details>`, and `@mentions`) and splits top-level sections for lazy composition.
 */
@Suppress("ReturnCount")
@Composable
fun rememberParsedMarkdown(
    markdown: String,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    repoRootRawImageUrl: String? = null,
    repoRootWebUrl: String? = null,
    webBaseUrl: String = com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl.current,
): List<MarkdownSection> {
    if (markdown.isBlank()) return emptyList()
    val isDark = LitHubTheme.extendedColors.isDark
    val cacheKey =
        remember(markdown, baseRawImageUrl, baseWebUrl, repoRootRawImageUrl, repoRootWebUrl, isDark, webBaseUrl) {
            MarkdownCacheKey(
                markdown = markdown,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                repoRootRawImageUrl = repoRootRawImageUrl,
                repoRootWebUrl = repoRootWebUrl,
                isDark = isDark,
                webBaseUrl = webBaseUrl,
            )
        }
    val cached = remember(cacheKey) { getCachedMarkdownSections(cacheKey) }
    if (cached != null) return cached

    if (markdown.length <= ASYNC_MARKDOWN_PARSE_THRESHOLD) {
        return remember(cacheKey) {
            preprocessGitHubMarkdownSections(
                rawMarkdown = markdown,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                repoRootRawImageUrl = repoRootRawImageUrl,
                repoRootWebUrl = repoRootWebUrl,
                isDark = isDark,
                webBaseUrl = webBaseUrl,
            ).also { putCachedMarkdownSections(cacheKey, it) }
        }
    }

    val parsed by produceState<List<MarkdownSection>>(
        initialValue = emptyList(),
        key1 = cacheKey,
    ) {
        val hit = getCachedMarkdownSections(cacheKey)
        if (hit != null) {
            value = hit
            return@produceState
        }
        value =
            withContext(Dispatchers.Default) {
                preprocessGitHubMarkdownSections(
                    rawMarkdown = markdown,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                    repoRootRawImageUrl = repoRootRawImageUrl,
                    repoRootWebUrl = repoRootWebUrl,
                    isDark = isDark,
                    webBaseUrl = webBaseUrl,
                ).also { putCachedMarkdownSections(cacheKey, it) }
            }
    }
    return parsed
}

/**
 * Tracks expand/collapse overrides for `<details>` blocks rendered via [litHubMarkdownItems]
 * so expanded sections can be flattened directly into independent lazy list items.
 */
@Stable
class MarkdownDetailsState {
    private val expandedOverrides = mutableStateMapOf<String, Boolean>()

    fun isExpanded(
        key: String,
        initiallyOpen: Boolean,
    ): Boolean = expandedOverrides[key] ?: initiallyOpen

    fun toggle(
        key: String,
        initiallyOpen: Boolean,
    ) {
        expandedOverrides[key] = !isExpanded(key, initiallyOpen)
    }

    fun expand(key: String) {
        expandedOverrides[key] = true
    }
}

@Composable
fun rememberMarkdownDetailsState(vararg keys: Any?): MarkdownDetailsState = remember(*keys) { MarkdownDetailsState() }

internal data class MarkdownAnchorTarget(
    val itemKey: String,
    val enclosingDetailsKeys: List<String>,
)

internal fun normalizeAnchorSlug(rawAnchor: String): String {
    val stripped = rawAnchor.trim().removePrefix("#").trim()
    if (stripped.isEmpty()) return ""
    val decoded =
        runCatching {
            URLDecoder.decode(stripped, StandardCharsets.UTF_8.name())
        }.getOrDefault(stripped)
    return decoded.trim().lowercase(Locale.ROOT)
}

internal fun candidateAnchorSlugs(rawAnchor: String): List<String> {
    val normalized = normalizeAnchorSlug(rawAnchor)
    if (normalized.isEmpty()) return emptyList()
    val candidates = LinkedHashSet<String>(3)
    candidates += normalized
    if (normalized.startsWith(USER_CONTENT_ANCHOR_PREFIX)) {
        val withoutPrefix = normalized.removePrefix(USER_CONTENT_ANCHOR_PREFIX)
        if (withoutPrefix.isNotEmpty()) candidates += withoutPrefix
    } else {
        candidates += "$USER_CONTENT_ANCHOR_PREFIX$normalized"
    }
    return candidates.toList()
}

internal fun findMarkdownAnchorTarget(
    blocks: List<MarkdownSection>,
    keyPrefix: String,
    rawAnchor: String,
): MarkdownAnchorTarget? {
    if (blocks.isEmpty()) return null
    val candidates = candidateAnchorSlugs(rawAnchor).toSet()
    if (candidates.isEmpty()) return null

    fun searchLevel(
        sections: List<MarkdownSection>,
        prefix: String,
        enclosingDetails: List<String>,
    ): MarkdownAnchorTarget? {
        sections.forEachIndexed { index, section ->
            val key = "${prefix}_${index}_${section::class.simpleName}"
            if (section.anchorIds.any { it in candidates }) {
                return MarkdownAnchorTarget(
                    itemKey = key,
                    enclosingDetailsKeys = enclosingDetails,
                )
            }
            if (section is MarkdownSection.Details) {
                val children =
                    section.bodySections.ifEmpty {
                        listOf(
                            MarkdownSection.Content(
                                markdown = section.body,
                                checkboxStartIndex = section.checkboxStartIndex,
                            ),
                        )
                    }
                val nested =
                    searchLevel(
                        sections = children,
                        prefix = "$key/body",
                        enclosingDetails = enclosingDetails + key,
                    )
                if (nested != null) return nested
            }
        }
        return null
    }

    return searchLevel(
        sections = blocks,
        prefix = keyPrefix,
        enclosingDetails = emptyList(),
    )
}

internal fun findFlattenedMarkdownItemIndex(
    blocks: List<MarkdownSection>,
    keyPrefix: String,
    targetItemKey: String,
    detailsState: MarkdownDetailsState?,
): Int? {
    if (blocks.isEmpty()) return null
    if (detailsState == null) {
        blocks.forEachIndexed { index, section ->
            if ("${keyPrefix}_${index}_${section::class.simpleName}" == targetItemKey) {
                return index
            }
        }
        return null
    }
    val flattened =
        flattenMarkdownSectionsForLazyList(
            blocks = blocks,
            keyPrefix = keyPrefix,
            isDetailsExpanded = detailsState::isExpanded,
        )
    return flattened.indexOfFirst { it.key == targetItemKey }.takeIf { it >= 0 }
}

/**
 * Creates a reusable `#anchor` click handler that maps a tapped heading slug to its
 * flattened lazy list item, expands any enclosing `<details>` wrappers, and animates
 * [listState] to the target heading offset by [headerItemCount].
 *
 * Returns `true` when the anchor matched a local heading/anchor and scrolling was initiated,
 * or `false` when no local match exists so [createMarkdownUriHandler] can fall back to
 * `baseWebUrl`.
 */
@Composable
fun rememberMarkdownAnchorNavigator(
    listState: LazyListState,
    blocks: List<MarkdownSection>,
    keyPrefix: String,
    headerItemCount: () -> Int = { 0 },
    detailsState: MarkdownDetailsState? = null,
): (String) -> Boolean {
    val coroutineScope = rememberCoroutineScope()
    val currentBlocks by rememberUpdatedState(blocks)
    val currentHeaderItemCount by rememberUpdatedState(headerItemCount)
    val currentDetailsState by rememberUpdatedState(detailsState)
    val currentReducedMotion by rememberUpdatedState(LitHubTheme.reducedMotion)
    return remember(listState, keyPrefix, coroutineScope) {
        { rawAnchor: String ->
            val target =
                findMarkdownAnchorTarget(
                    blocks = currentBlocks,
                    keyPrefix = keyPrefix,
                    rawAnchor = rawAnchor,
                )
            if (target == null) {
                false
            } else {
                val activeDetailsState = currentDetailsState
                var expandedAny = false
                if (activeDetailsState != null && target.enclosingDetailsKeys.isNotEmpty()) {
                    target.enclosingDetailsKeys.forEach { detailsKey ->
                        if (!activeDetailsState.isExpanded(detailsKey, initiallyOpen = false)) {
                            expandedAny = true
                        }
                        activeDetailsState.expand(detailsKey)
                    }
                }
                val relativeIndex =
                    findFlattenedMarkdownItemIndex(
                        blocks = currentBlocks,
                        keyPrefix = keyPrefix,
                        targetItemKey = target.itemKey,
                        detailsState = activeDetailsState,
                    )
                if (relativeIndex == null) {
                    false
                } else {
                    val targetIndex = (currentHeaderItemCount() + relativeIndex).coerceAtLeast(0)
                    coroutineScope.launch {
                        if (expandedAny) {
                            withFrameNanos { }
                        }
                        runCatching {
                            listState.scrollToItemRespectingMotion(targetIndex, currentReducedMotion)
                        }.getOrElse { }
                    }
                    true
                }
            }
        }
    }
}

internal sealed interface LazyMarkdownItem {
    val key: String
    val contentType: String
    val depth: Int
    val isFirstInDetails: Boolean
    val hasNextSibling: Boolean

    data class Section(
        override val key: String,
        override val depth: Int,
        override val isFirstInDetails: Boolean,
        override val hasNextSibling: Boolean,
        val section: MarkdownSection,
    ) : LazyMarkdownItem {
        override val contentType: String = section::class.simpleName ?: "Section"
    }

    data class DetailsHeader(
        override val key: String,
        override val depth: Int,
        override val isFirstInDetails: Boolean,
        override val hasNextSibling: Boolean,
        val section: MarkdownSection.Details,
        val expanded: Boolean,
    ) : LazyMarkdownItem {
        override val contentType: String = "DetailsHeader"
    }

    data class DetailsFooter(
        override val key: String,
        override val depth: Int,
        override val hasNextSibling: Boolean,
    ) : LazyMarkdownItem {
        override val contentType: String = "DetailsFooter"
        override val isFirstInDetails: Boolean = false
    }
}

internal fun flattenMarkdownSectionsForLazyList(
    blocks: List<MarkdownSection>,
    keyPrefix: String,
    isDetailsExpanded: (key: String, initiallyOpen: Boolean) -> Boolean,
): List<LazyMarkdownItem> {
    if (blocks.isEmpty()) return emptyList()
    val out = ArrayList<LazyMarkdownItem>(blocks.size)

    fun appendLevel(
        sections: List<MarkdownSection>,
        prefix: String,
        depth: Int,
    ) {
        sections.forEachIndexed { index, section ->
            val key = "${prefix}_${index}_${section::class.simpleName}"
            val isFirstInDetails = depth > 0 && index == 0
            val hasNextSibling = index < sections.lastIndex
            if (section is MarkdownSection.Details) {
                val expanded = isDetailsExpanded(key, section.initiallyOpen)
                out +=
                    LazyMarkdownItem.DetailsHeader(
                        key = key,
                        depth = depth,
                        isFirstInDetails = isFirstInDetails,
                        hasNextSibling = hasNextSibling,
                        section = section,
                        expanded = expanded,
                    )
                if (expanded) {
                    val children =
                        section.bodySections.ifEmpty {
                            listOf(
                                MarkdownSection.Content(
                                    markdown = section.body,
                                    checkboxStartIndex = section.checkboxStartIndex,
                                ),
                            )
                        }
                    appendLevel(
                        sections = children,
                        prefix = "$key/body",
                        depth = depth + 1,
                    )
                    out +=
                        LazyMarkdownItem.DetailsFooter(
                            key = "$key/_footer",
                            depth = depth,
                            hasNextSibling = hasNextSibling,
                        )
                }
            } else {
                out +=
                    LazyMarkdownItem.Section(
                        key = key,
                        depth = depth,
                        isFirstInDetails = isFirstInDetails,
                        hasNextSibling = hasNextSibling,
                        section = section,
                    )
            }
        }
    }

    appendLevel(sections = blocks, prefix = keyPrefix, depth = 0)
    return out
}

/**
 * Emits preprocessed [MarkdownSection]s lazily into a parent [LazyListScope].
 *
 * When [detailsState] is supplied, expanded `<details>` blocks are flattened into independent
 * lazy items so large collapsible sections compose incrementally without triggering layout
 * size animations inside the parent `LazyColumn`.
 */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
fun LazyListScope.litHubMarkdownItems(
    blocks: List<MarkdownSection>,
    keyPrefix: String = "md",
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
    onAnchorClick: ((String) -> Boolean)? = null,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    detailsState: MarkdownDetailsState? = null,
    onTaskCheckboxToggle: ((Int, Boolean) -> Unit)? = null,
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
) {
    val effectiveWebUrl = baseWebUrl ?: deriveBaseWebUrl(baseRawImageUrl, webBaseUrl)
    if (detailsState == null) {
        itemsIndexed(
            items = blocks,
            key = { index, section -> "${keyPrefix}_${index}_${section::class.simpleName}" },
            contentType = { _, section -> section::class.simpleName },
        ) { index, section ->
            val layoutDirection = LocalLayoutDirection.current
            val startPadding = contentPadding.calculateStartPadding(layoutDirection)
            val endPadding = contentPadding.calculateEndPadding(layoutDirection)
            val topPadding = contentPadding.calculateTopPadding()
            val bottomPadding = contentPadding.calculateBottomPadding()
            val horizontalPadding = minOf(startPadding, endPadding)
            val remainingStart = (startPadding - horizontalPadding).coerceAtLeast(0.dp)
            val remainingEnd = (endPadding - horizontalPadding).coerceAtLeast(0.dp)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start = remainingStart,
                            top = topPadding,
                            end = remainingEnd,
                            bottom = bottomPadding + if (index < blocks.lastIndex) 10.dp else 0.dp,
                        ),
            ) {
                MarkdownSectionView(
                    section = section,
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                    onAnchorClick = onAnchorClick,
                    baseWebUrl = effectiveWebUrl,
                    pageWebUrl = pageWebUrl,
                    contentHorizontalPadding = horizontalPadding,
                    onTaskCheckboxToggle = onTaskCheckboxToggle,
                )
            }
        }
        return
    }

    val flattened =
        flattenMarkdownSectionsForLazyList(
            blocks = blocks,
            keyPrefix = keyPrefix,
            isDetailsExpanded = detailsState::isExpanded,
        )
    items(
        items = flattened,
        key = { it.key },
        contentType = { it.contentType },
    ) { item ->
        val extended = LitHubTheme.extendedColors
        val layoutDirection = LocalLayoutDirection.current
        val startPadding = contentPadding.calculateStartPadding(layoutDirection)
        val endPadding = contentPadding.calculateEndPadding(layoutDirection)
        val topPadding = contentPadding.calculateTopPadding()
        val bottomPadding = contentPadding.calculateBottomPadding()
        val horizontalPadding = minOf(startPadding, endPadding)
        val remainingStart = (startPadding - horizontalPadding).coerceAtLeast(0.dp)
        val remainingEnd = (endPadding - horizontalPadding).coerceAtLeast(0.dp)
        val depth = item.depth
        val topGap =
            if (depth > 0 && item.isFirstInDetails) {
                10.dp
            } else if (depth == 0) {
                topPadding
            } else {
                0.dp
            }
        val siblingGap =
            if (item.hasNextSibling) {
                if (depth == 0) 10.dp else 8.dp
            } else {
                0.dp
            }

        when (item) {
            is LazyMarkdownItem.DetailsHeader -> {
                val cardStart = startPadding + DetailsCardNestedInset * depth
                val cardEnd = endPadding + DetailsCardNestedInset * depth
                val bottomGap = if (item.expanded) 0.dp else (if (depth == 0) bottomPadding else 0.dp) + siblingGap
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .drawDetailsAncestorChrome(
                                startPadding = startPadding,
                                endPadding = endPadding,
                                depth = depth,
                                cardSurface = extended.cardSurface,
                                hairline = extended.hairline,
                            ).padding(
                                start = cardStart,
                                top = topGap,
                                end = cardEnd,
                                bottom = bottomGap,
                            ),
                ) {
                    val cardModifier =
                        if (item.expanded) {
                            Modifier
                                .fillMaxWidth()
                                .clip(DetailsHeaderOpenShape)
                                .background(extended.cardSurface)
                                .drawDetailsOpenTopBorder(extended.hairline)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .clip(DetailsCardShape)
                                .background(extended.cardSurface)
                                .border(0.5.dp, extended.hairline, DetailsCardShape)
                        }
                    Column(modifier = cardModifier) {
                        MarkdownDetailsHeader(
                            section = item.section,
                            expanded = item.expanded,
                            onToggle = {
                                detailsState.toggle(item.key, item.section.initiallyOpen)
                            },
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                            onAnchorClick = onAnchorClick,
                            baseWebUrl = effectiveWebUrl,
                            pageWebUrl = pageWebUrl,
                        )
                        if (item.expanded) {
                            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                        }
                    }
                }
            }

            is LazyMarkdownItem.DetailsFooter -> {
                val cardStart = startPadding + DetailsCardNestedInset * depth
                val cardEnd = endPadding + DetailsCardNestedInset * depth
                val bottomGap = (if (depth == 0) bottomPadding else 0.dp) + siblingGap
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .drawDetailsAncestorChrome(
                                startPadding = startPadding,
                                endPadding = endPadding,
                                depth = depth,
                                cardSurface = extended.cardSurface,
                                hairline = extended.hairline,
                            ).padding(
                                start = cardStart,
                                end = cardEnd,
                                bottom = bottomGap,
                            ),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(DetailsFooterShape)
                                .background(extended.cardSurface)
                                .drawDetailsOpenBottomBorder(extended.hairline),
                    )
                }
            }

            is LazyMarkdownItem.Section -> {
                if (depth == 0) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = remainingStart,
                                    top = topGap,
                                    end = remainingEnd,
                                    bottom = bottomPadding + siblingGap,
                                ),
                    ) {
                        MarkdownSectionView(
                            section = item.section,
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                            onAnchorClick = onAnchorClick,
                            baseWebUrl = effectiveWebUrl,
                            pageWebUrl = pageWebUrl,
                            contentHorizontalPadding = horizontalPadding,
                            onTaskCheckboxToggle = onTaskCheckboxToggle,
                        )
                    }
                } else {
                    val parentStart = startPadding + DetailsCardNestedInset * (depth - 1)
                    val parentEnd = endPadding + DetailsCardNestedInset * (depth - 1)
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .drawDetailsAncestorChrome(
                                    startPadding = startPadding,
                                    endPadding = endPadding,
                                    depth = depth,
                                    cardSurface = extended.cardSurface,
                                    hairline = extended.hairline,
                                ).padding(
                                    start = parentStart,
                                    top = topGap,
                                    end = parentEnd,
                                    bottom = siblingGap,
                                ),
                    ) {
                        MarkdownSectionView(
                            section = item.section,
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                            onAnchorClick = onAnchorClick,
                            baseWebUrl = effectiveWebUrl,
                            pageWebUrl = pageWebUrl,
                            contentHorizontalPadding = DetailsCardNestedInset,
                            onTaskCheckboxToggle = onTaskCheckboxToggle,
                        )
                    }
                }
            }
        }
    }
}

/**
 * GitHub Flavored Markdown renderer backed by `multiplatform-markdown-renderer-m3`,
 * Coil 3 image loading, and [LitHubSyntaxHighlighter].
 *
 * When [contentHorizontalPadding] is non-zero, prose, headings, lists, alerts, and details cards
 * are inset by [contentHorizontalPadding], while top-level tables and code blocks bleed
 * edge-to-edge with zero outer horizontal margin and [RectangleShape].
 */
@Composable
fun LitHubMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
    repoRootRawImageUrl: String? = null,
    repoRootWebUrl: String? = null,
    contentHorizontalPadding: Dp = 0.dp,
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
    onAnchorClick: ((String) -> Boolean)? = null,
    onTaskCheckboxToggle: ((Int, Boolean) -> Unit)? = null,
) {
    val activeWebBaseUrl = com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl.current
    val effectiveWebUrl = baseWebUrl ?: deriveBaseWebUrl(baseRawImageUrl, activeWebBaseUrl)
    val sections =
        rememberParsedMarkdown(
            markdown = markdown,
            baseRawImageUrl = baseRawImageUrl,
            baseWebUrl = baseWebUrl,
            repoRootRawImageUrl = repoRootRawImageUrl,
            repoRootWebUrl = repoRootWebUrl,
            webBaseUrl = activeWebBaseUrl,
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
                onAnchorClick = onAnchorClick,
                baseWebUrl = effectiveWebUrl,
                pageWebUrl = pageWebUrl,
                contentHorizontalPadding = contentHorizontalPadding,
                onTaskCheckboxToggle = onTaskCheckboxToggle,
            )
        }
    }
}

@Composable
private fun MarkdownSectionView(
    section: MarkdownSection,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
    onAnchorClick: ((String) -> Boolean)? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
    contentHorizontalPadding: Dp = 0.dp,
    onTaskCheckboxToggle: ((Int, Boolean) -> Unit)? = null,
) {
    when (section) {
        is MarkdownSection.Content ->
            LitHubMarkdownCore(
                content = section.markdown,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
                onAnchorClick = onAnchorClick,
                baseWebUrl = baseWebUrl,
                pageWebUrl = pageWebUrl,
                contentHorizontalPadding = contentHorizontalPadding,
                checkboxStartIndex = section.checkboxStartIndex,
                onTaskCheckboxToggle = onTaskCheckboxToggle,
            )

        is MarkdownSection.Alert ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = contentHorizontalPadding),
            ) {
                MarkdownAlertCard(
                    section = section,
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                    onAnchorClick = onAnchorClick,
                    baseWebUrl = baseWebUrl,
                    pageWebUrl = pageWebUrl,
                    onTaskCheckboxToggle = onTaskCheckboxToggle,
                )
            }

        is MarkdownSection.Details ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = contentHorizontalPadding),
            ) {
                MarkdownDetailsCard(
                    section = section,
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                    onAnchorClick = onAnchorClick,
                    baseWebUrl = baseWebUrl,
                    pageWebUrl = pageWebUrl,
                    onTaskCheckboxToggle = onTaskCheckboxToggle,
                )
            }
    }
}

private val DetailsCardNestedInset = 12.dp
private val DetailsCardShape = LitHubCardShape
private val DetailsHeaderOpenShape = LitHubCardShape
private val DetailsFooterShape = LitHubCardShape
private val AlertCardShape = RoundedCornerShape(0.dp)
private val CheckboxShape = RoundedCornerShape(0.dp)

private fun Modifier.drawDetailsAncestorChrome(
    startPadding: Dp,
    endPadding: Dp,
    depth: Int,
    cardSurface: Color,
    hairline: Color,
): Modifier {
    if (depth <= 0) return this
    return drawBehind {
        val strokePx = 0.5.dp.toPx()
        val halfStroke = strokePx / 2f
        val insetPx = DetailsCardNestedInset.toPx()
        val startPx = startPadding.toPx()
        val endPx = endPadding.toPx()
        for (level in 0 until depth) {
            val left = startPx + level * insetPx
            val right = size.width - (endPx + level * insetPx)
            if (right <= left) break
            drawRect(
                color = cardSurface,
                topLeft = Offset(left, 0f),
                size = Size(right - left, size.height),
            )
            drawLine(
                color = hairline,
                start = Offset(left + halfStroke, 0f),
                end = Offset(left + halfStroke, size.height),
                strokeWidth = strokePx,
            )
            drawLine(
                color = hairline,
                start = Offset(right - halfStroke, 0f),
                end = Offset(right - halfStroke, size.height),
                strokeWidth = strokePx,
            )
        }
    }
}

private fun Modifier.drawDetailsOpenTopBorder(hairline: Color): Modifier =
    drawWithCache {
        val strokePx = 0.5.dp.toPx()
        val halfStroke = strokePx / 2f
        val path =
            Path().apply {
                moveTo(halfStroke, size.height)
                lineTo(halfStroke, halfStroke)
                lineTo(size.width - halfStroke, halfStroke)
                lineTo(size.width - halfStroke, size.height)
            }
        val stroke = Stroke(width = strokePx)
        onDrawBehind {
            drawPath(
                path = path,
                color = hairline,
                style = stroke,
            )
        }
    }

private fun Modifier.drawDetailsOpenBottomBorder(hairline: Color): Modifier =
    drawWithCache {
        val strokePx = 0.5.dp.toPx()
        val halfStroke = strokePx / 2f
        val path =
            Path().apply {
                moveTo(halfStroke, 0f)
                lineTo(halfStroke, size.height - halfStroke)
                lineTo(size.width - halfStroke, size.height - halfStroke)
                lineTo(size.width - halfStroke, 0f)
            }
        val stroke = Stroke(width = strokePx)
        onDrawBehind {
            drawPath(
                path = path,
                color = hairline,
                style = stroke,
            )
        }
    }

@Composable
private fun MarkdownAlertCard(
    section: MarkdownSection.Alert,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
    onAnchorClick: ((String) -> Boolean)? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
    onTaskCheckboxToggle: ((Int, Boolean) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val (accentColor, containerColor, icon) =
        when (section.type) {
            GitHubAlertType.NOTE ->
                Triple(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isDark) 0.45f else 0.55f),
                    Icons.Rounded.Info,
                )

            GitHubAlertType.TIP ->
                Triple(
                    extended.emerald,
                    extended.emeraldContainer.copy(alpha = if (extended.isDark) 0.55f else 0.7f),
                    LitHubIcons.WbSunny,
                )

            GitHubAlertType.IMPORTANT ->
                Triple(
                    extended.purple,
                    extended.purpleContainer.copy(alpha = if (extended.isDark) 0.55f else 0.7f),
                    LitHubIcons.ChatBubbleOutline,
                )

            GitHubAlertType.WARNING ->
                Triple(
                    extended.amber,
                    extended.amberContainer.copy(alpha = if (extended.isDark) 0.55f else 0.7f),
                    Icons.Rounded.Warning,
                )

            GitHubAlertType.CAUTION ->
                Triple(
                    extended.coral,
                    extended.coralContainer.copy(alpha = if (extended.isDark) 0.55f else 0.7f),
                    LitHubIcons.ErrorOutline,
                )
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(AlertCardShape)
                .background(containerColor)
                .border(0.5.dp, accentColor.copy(alpha = 0.25f), AlertCardShape)
                .drawBehind {
                    val barWidthPx = 3.dp.toPx()
                    drawRect(
                        color = accentColor,
                        size = Size(barWidthPx, size.height),
                    )
                }.padding(start = 3.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val alertLabel = stringResource(section.type.labelRes)
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = alertLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
            )
        }
        if (section.body.isNotBlank()) {
            LitHubMarkdownCore(
                content = section.body,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
                onAnchorClick = onAnchorClick,
                baseWebUrl = baseWebUrl,
                pageWebUrl = pageWebUrl,
                contentHorizontalPadding = 12.dp,
                checkboxStartIndex = section.checkboxStartIndex,
                onTaskCheckboxToggle = onTaskCheckboxToggle,
            )
        }
    }
}

@Composable
private fun MarkdownTaskCheckbox(
    checked: Boolean,
    modifier: Modifier = Modifier,
    onToggle: ((Boolean) -> Unit)? = null,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outline
    val visualBox: @Composable (Modifier) -> Unit = { boxModifier ->
        Box(
            modifier =
                boxModifier
                    .size(16.dp)
                    .clip(CheckboxShape)
                    .then(
                        if (checked) {
                            Modifier.background(accentColor)
                        } else {
                            Modifier.border(1.25.dp, borderColor, CheckboxShape)
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = LitHubIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
    if (onToggle != null) {
        Box(
            modifier =
                modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .toggleable(
                        value = checked,
                        role = Role.Checkbox,
                        onValueChange = onToggle,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            visualBox(Modifier)
        }
    } else {
        val stateLabel =
            stringResource(
                if (checked) {
                    com.lithub.android.core.designsystem.R.string.designsystem_markdown_checkbox_checked
                } else {
                    com.lithub.android.core.designsystem.R.string.designsystem_markdown_checkbox_unchecked
                },
            )
        visualBox(
            modifier
                .padding(top = 4.dp, end = 8.dp)
                .semantics { stateDescription = stateLabel },
        )
    }
}

@Composable
private fun MarkdownDetailsHeader(
    section: MarkdownSection.Details,
    expanded: Boolean,
    onToggle: () -> Unit,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
    onAnchorClick: ((String) -> Boolean)? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
) {
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val iconPx = with(LocalDensity.current) { 16.dp.roundToPx().coerceAtLeast(16) }
    val reducedMotion = LitHubTheme.reducedMotion
    val chevronRotation =
        animateFloatAsState(
            targetValue = if (expanded) 90f else 0f,
            animationSpec = if (reducedMotion) snap() else LitHubMotion.FastFloatSpatialSpec,
            label = "detailsChevron",
        )
    val disclosureState =
        stringResource(
            if (expanded) {
                com.lithub.android.core.designsystem.R.string.designsystem_markdown_details_expanded
            } else {
                com.lithub.android.core.designsystem.R.string.designsystem_markdown_details_collapsed
            },
        )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { stateDescription = disclosureState }
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = chevronRotation.value },
        )
        Spacer(modifier = Modifier.width(6.dp))
        section.summaryIcons.forEach { iconUrl ->
            if (!isAllowedRemoteImageUrl(iconUrl)) return@forEach
            var loadFailed by remember(iconUrl) { mutableStateOf(false) }
            if (!loadFailed) {
                val iconRequest =
                    remember(iconUrl, context, iconPx) {
                        ImageRequest
                            .Builder(context)
                            .data(iconUrl)
                            .size(iconPx, iconPx)
                            .crossfade(false)
                            .build()
                    }
                AsyncImage(
                    model = iconRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    onError = { error ->
                        loadFailed = true
                        if (isDebuggable(context)) {
                            Log.w(
                                "LitHubMarkdown",
                                "Summary icon failed to load (${error.result.throwable.javaClass.simpleName})",
                            )
                        }
                    },
                    modifier =
                        Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(0.dp)),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
        }
        val linkColor = MaterialTheme.colorScheme.primary
        val codeBg = Color.Black.copy(alpha = if (extended.isDark) 0.28f else 0.05f)
        val summaryAnnotated =
            remember(section.summaryMarkdown, linkColor, codeBg) {
                buildSummaryAnnotatedString(
                    summaryMarkdown = section.summaryMarkdown,
                    linkColor = linkColor,
                    codeBackground = codeBg,
                )
            }
        val fallbackUriHandler = LocalUriHandler.current
        val externalUrlOpener = LocalExternalUrlOpener.current
        val activeWebBaseUrl = com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl.current
        val summaryUriHandler =
            remember(
                onLinkClick,
                onUserClick,
                onAnchorClick,
                baseWebUrl,
                pageWebUrl,
                externalUrlOpener,
                fallbackUriHandler,
                activeWebBaseUrl,
            ) {
                createMarkdownUriHandler(
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                    fallbackUriHandler = fallbackUriHandler,
                    onAnchorClick = onAnchorClick,
                    onAnchorFallbackClick = externalUrlOpener,
                    baseWebUrl = baseWebUrl,
                    pageWebUrl = pageWebUrl,
                    webBaseUrl = activeWebBaseUrl,
                )
            }
        CompositionLocalProvider(LocalUriHandler provides summaryUriHandler) {
            Text(
                text = summaryAnnotated,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MarkdownDetailsCard(
    section: MarkdownSection.Details,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
    onAnchorClick: ((String) -> Boolean)? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
    onTaskCheckboxToggle: ((Int, Boolean) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    var expanded by remember(section) { mutableStateOf(section.initiallyOpen) }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(DetailsCardShape)
                .background(extended.cardSurface)
                .border(0.5.dp, extended.hairline, DetailsCardShape),
    ) {
        MarkdownDetailsHeader(
            section = section,
            expanded = expanded,
            onToggle = { expanded = !expanded },
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
            onAnchorClick = onAnchorClick,
            baseWebUrl = baseWebUrl,
            pageWebUrl = pageWebUrl,
        )
        if (expanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val children =
                        section.bodySections.ifEmpty {
                            listOf(
                                MarkdownSection.Content(
                                    markdown = section.body,
                                    checkboxStartIndex = section.checkboxStartIndex,
                                ),
                            )
                        }
                    children.forEach { child ->
                        MarkdownSectionView(
                            section = child,
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                            onAnchorClick = onAnchorClick,
                            baseWebUrl = baseWebUrl,
                            pageWebUrl = pageWebUrl,
                            contentHorizontalPadding = 12.dp,
                            onTaskCheckboxToggle = onTaskCheckboxToggle,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LitHubMarkdownCore(
    content: String,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
    onAnchorClick: ((String) -> Boolean)? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
    contentHorizontalPadding: Dp = 0.dp,
    checkboxStartIndex: Int = 0,
    onTaskCheckboxToggle: ((Int, Boolean) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val fallbackUriHandler = LocalUriHandler.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val externalImagePreviewer = LocalImagePreviewer.current
    val activeWebBaseUrl = com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl.current
    var localPreviewRequest by remember { mutableStateOf<MediaPreviewRequest?>(null) }

    val imagePreviewer: (MediaPreviewRequest) -> Unit =
        remember(externalImagePreviewer) {
            { request ->
                if (externalImagePreviewer != null) {
                    externalImagePreviewer(request)
                } else {
                    localPreviewRequest = request
                }
            }
        }

    val uriHandler =
        remember(
            onLinkClick,
            onUserClick,
            onAnchorClick,
            baseWebUrl,
            pageWebUrl,
            externalUrlOpener,
            fallbackUriHandler,
            imagePreviewer,
            activeWebBaseUrl,
        ) {
            createMarkdownUriHandler(
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
                fallbackUriHandler = fallbackUriHandler,
                onImagePreview = imagePreviewer,
                onAnchorClick = onAnchorClick,
                onAnchorFallbackClick = externalUrlOpener,
                baseWebUrl = baseWebUrl,
                pageWebUrl = pageWebUrl,
                webBaseUrl = activeWebBaseUrl,
            )
        }

    val inlineCodeBg = Color.Black.copy(alpha = if (extended.isDark) 0.28f else 0.05f)
    val colors =
        markdownColor(
            text = MaterialTheme.colorScheme.onSurface,
            codeBackground = extended.codeWell,
            inlineCodeBackground = inlineCodeBg,
            dividerColor = extended.hairline,
            tableBackground = extended.cardSurface,
        )

    val dimens =
        markdownDimens(
            tableCellWidth = 148.dp,
            tableCellPadding = 10.dp,
            tableCornerSize = 0.dp,
        )

    val typography =
        markdownTypography(
            h1 = MaterialTheme.typography.headlineMedium,
            h2 = MaterialTheme.typography.titleLarge,
            h3 = MaterialTheme.typography.titleMedium,
            h4 = MaterialTheme.typography.titleSmall,
            h5 = MaterialTheme.typography.titleSmall,
            h6 = MaterialTheme.typography.labelLarge,
            text = MaterialTheme.typography.bodyLarge,
            code = LitHubTheme.codeTextStyle,
            inlineCode =
                LitHubInlineCodeTextStyle.copy(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                ),
            quote =
                MaterialTheme.typography.bodyLarge.copy(
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            paragraph = MaterialTheme.typography.bodyLarge,
            ordered = MaterialTheme.typography.bodyLarge,
            bullet = MaterialTheme.typography.bodyLarge,
            list = MaterialTheme.typography.bodyLarge,
            table = MaterialTheme.typography.bodyMedium,
            textLink =
                TextLinkStyles(
                    style =
                        SpanStyle(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            textDecoration = TextDecoration.Underline,
                        ),
                ),
        )

    val edgePadding = if (contentHorizontalPadding > 0.dp) contentHorizontalPadding else 12.dp

    // Cache parsed AST state per markdown chunk and parse immediately when uncached so
    // LazyColumn items re-entering from above never emit a 0px Loading frame (which clamps
    // firstVisibleItemScrollOffset to 0 and jumps the viewport back to the top).
    val cachedAstState = remember(content) { getCachedMarkdownAstState(content) }
    val markdownState =
        if (cachedAstState == null) {
            rememberMarkdownState(
                content = content,
                retainState = true,
                immediate = true,
            )
        } else {
            null
        }
    val resolvedMarkdownState: MarkdownParseState =
        if (cachedAstState != null) {
            cachedAstState
        } else {
            val current by markdownState!!.state.collectAsState()
            if (current is MarkdownParseState.Success) {
                LaunchedEffect(content, current) {
                    putCachedMarkdownAstState(content, current as MarkdownParseState.Success)
                }
            }
            current
        }

    val checkboxIndexByOffset =
        remember(resolvedMarkdownState) {
            collectMarkdownCheckboxIndexMap(resolvedMarkdownState)
        }
    val currentOnTaskCheckboxToggle by rememberUpdatedState(onTaskCheckboxToggle)
    val hasTaskCheckboxToggle = onTaskCheckboxToggle != null

    val components =
        remember(
            contentHorizontalPadding,
            edgePadding,
            checkboxStartIndex,
            checkboxIndexByOffset,
            hasTaskCheckboxToggle,
        ) {
            markdownComponents(
                heading1 = { LitHubMarkdownHeading { CurrentComponentsBridge.heading1(it) } },
                heading2 = { LitHubMarkdownHeading { CurrentComponentsBridge.heading2(it) } },
                heading3 = { LitHubMarkdownHeading { CurrentComponentsBridge.heading3(it) } },
                heading4 = { LitHubMarkdownHeading { CurrentComponentsBridge.heading4(it) } },
                heading5 = { LitHubMarkdownHeading { CurrentComponentsBridge.heading5(it) } },
                heading6 = { LitHubMarkdownHeading { CurrentComponentsBridge.heading6(it) } },
                setextHeading1 = { LitHubMarkdownHeading { CurrentComponentsBridge.setextHeading1(it) } },
                setextHeading2 = { LitHubMarkdownHeading { CurrentComponentsBridge.setextHeading2(it) } },
                codeBlock = {
                    val bleed =
                        if (it.node.parent?.type == MarkdownElementTypes.MARKDOWN_FILE) {
                            contentHorizontalPadding
                        } else {
                            0.dp
                        }
                    LitHubMarkdownCodeBlock(
                        content = it.content,
                        node = it.node,
                        isFence = false,
                        bleedHorizontal = bleed,
                        edgeHorizontalPadding = edgePadding,
                    )
                },
                codeFence = {
                    val bleed =
                        if (it.node.parent?.type == MarkdownElementTypes.MARKDOWN_FILE) {
                            contentHorizontalPadding
                        } else {
                            0.dp
                        }
                    LitHubMarkdownCodeBlock(
                        content = it.content,
                        node = it.node,
                        isFence = true,
                        bleedHorizontal = bleed,
                        edgeHorizontalPadding = edgePadding,
                    )
                },
                checkbox = {
                    val checked = isMarkdownCheckboxChecked(it.node.getTextInNode(it.content))
                    val localIndex = checkboxIndexByOffset[it.node.startOffset]
                    val onToggle: ((Boolean) -> Unit)? =
                        if (hasTaskCheckboxToggle && localIndex != null) {
                            { nextChecked ->
                                currentOnTaskCheckboxToggle?.invoke(checkboxStartIndex + localIndex, nextChecked)
                            }
                        } else {
                            null
                        }
                    MarkdownTaskCheckbox(
                        checked = checked,
                        onToggle = onToggle,
                    )
                },
                paragraph = {
                    val blockImages = extractStandaloneBlockImages(it.content, it.node)
                    if (blockImages != null) {
                        MarkdownBlockImages(images = blockImages)
                    } else {
                        MarkdownParagraph(
                            content = it.content,
                            node = it.node,
                            style = it.typography.paragraph,
                        )
                    }
                },
                table = {
                    val bleed =
                        if (it.node.parent?.type == MarkdownElementTypes.MARKDOWN_FILE) {
                            contentHorizontalPadding
                        } else {
                            0.dp
                        }
                    LitHubMarkdownTable(
                        content = it.content,
                        node = it.node,
                        style = it.typography.table,
                        bleedHorizontal = bleed,
                        edgeHorizontalPadding = edgePadding,
                    )
                },
            )
        }

    CompositionLocalProvider(
        LocalUriHandler provides uriHandler,
        LocalImagePreviewer provides imagePreviewer,
    ) {
        Markdown(
            state = resolvedMarkdownState,
            colors = colors,
            typography = typography,
            dimens = dimens,
            imageTransformer = SafeCoil3ImageTransformer,
            components = components,
            animations = NoOpMarkdownAnimations,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = contentHorizontalPadding),
        )
    }

    localPreviewRequest?.let { request ->
        LitHubImageViewerDialog(
            request = request,
            onDismiss = { localPreviewRequest = null },
        )
    }
}

private fun Modifier.bleedHorizontal(padding: Dp): Modifier {
    if (padding <= 0.dp) return this
    return layout { measurable, constraints ->
        val bleedPx = padding.roundToPx()
        val extraWidth = bleedPx * 2
        val expandedConstraints =
            constraints.copy(
                minWidth =
                    if (constraints.hasBoundedWidth) {
                        (constraints.minWidth + extraWidth).coerceAtLeast(0)
                    } else {
                        constraints.minWidth
                    },
                maxWidth =
                    if (constraints.hasBoundedWidth) {
                        constraints.maxWidth + extraWidth
                    } else {
                        constraints.maxWidth
                    },
            )
        val placeable = measurable.measure(expandedConstraints)
        val reportedWidth = (placeable.width - extraWidth).coerceAtLeast(0)
        layout(reportedWidth, placeable.height) {
            placeable.placeRelative(x = -bleedPx, y = 0)
        }
    }
}

@Immutable
internal data class ParsedCodeBlock(
    val code: String,
    val language: String?,
)

private fun lineStartOffset(
    content: String,
    offset: Int,
): Int {
    if (offset <= 0) return 0
    val prevNewline = content.lastIndexOf('\n', offset - 1)
    return if (prevNewline < 0) 0 else prevNewline + 1
}

private fun visualColumn(
    content: String,
    lineStart: Int,
    endOffset: Int,
): Int {
    var col = 0
    val safeEnd = endOffset.coerceAtMost(content.length)
    for (i in lineStart until safeEnd) {
        col = if (content[i] == '\t') col + (4 - (col % 4)) else col + 1
    }
    return col
}

private fun leadingSpaceColumns(
    line: String,
    startColumn: Int = 0,
): Int {
    var col = startColumn
    var added = 0
    for (ch in line) {
        when (ch) {
            ' ' -> {
                col += 1
                added += 1
            }

            '\t' -> {
                val tabWidth = 4 - (col % 4)
                col += tabWidth
                added += tabWidth
            }

            else -> break
        }
    }
    return added
}

private fun stripLeadingColumns(
    line: String,
    columnsToStrip: Int,
    startColumn: Int = 0,
): String {
    if (columnsToStrip <= 0 || line.isEmpty()) return line
    var stripped = 0
    var col = startColumn
    var index = 0
    while (index < line.length && stripped < columnsToStrip) {
        when (line[index]) {
            ' ' -> {
                stripped += 1
                col += 1
                index += 1
            }

            '\t' -> {
                val tabWidth = 4 - (col % 4)
                val remaining = columnsToStrip - stripped
                if (tabWidth <= remaining) {
                    stripped += tabWidth
                    col += tabWidth
                    index += 1
                } else {
                    return " ".repeat(tabWidth - remaining) + line.substring(index + 1)
                }
            }

            else -> break
        }
    }
    return if (index == 0) line else line.substring(index)
}

internal fun parseCodeFenceNode(
    content: String,
    node: ASTNode,
): ParsedCodeBlock {
    val children = node.children
    val lang =
        children
            .firstOrNull { it.type == MarkdownTokenTypes.FENCE_LANG }
            ?.getTextInNode(content)
            ?.toString()
            ?.trim()
            ?.takeWhile { !it.isWhitespace() }
            ?.ifBlank { null }

    val firstEolIndex = children.indexOfFirst { it.type == MarkdownTokenTypes.EOL }
    if (firstEolIndex < 0 || firstEolIndex + 1 >= children.size) {
        return ParsedCodeBlock(code = "", language = lang)
    }
    val fenceStartNode = children.firstOrNull { it.type == MarkdownTokenTypes.CODE_FENCE_START }
    val fenceColumn =
        if (fenceStartNode != null) {
            val fenceLineStart = lineStartOffset(content, fenceStartNode.startOffset)
            visualColumn(content, fenceLineStart, fenceStartNode.startOffset)
        } else {
            0
        }

    val endFenceIndex = children.indexOfLast { it.type == MarkdownTokenTypes.CODE_FENCE_END }
    val limit = if (endFenceIndex > firstEolIndex) endFenceIndex else children.size
    val sb = StringBuilder()
    for (i in (firstEolIndex + 1) until limit) {
        val child = children[i]
        when (child.type) {
            MarkdownTokenTypes.CODE_FENCE_CONTENT -> {
                val raw = child.getTextInNode(content).toString()
                val childLineStart = lineStartOffset(content, child.startOffset)
                val childColumn = visualColumn(content, childLineStart, child.startOffset)
                val indentToStrip = (fenceColumn - childColumn).coerceAtLeast(0)
                sb.append(stripLeadingColumns(raw, indentToStrip, childColumn))
            }

            MarkdownTokenTypes.EOL -> sb.append('\n')
        }
    }
    val code = sb.toString().removeSuffix("\r\n").removeSuffix("\n")
    return ParsedCodeBlock(code = code, language = lang)
}

internal fun parseCodeBlockNode(
    content: String,
    node: ASTNode,
): ParsedCodeBlock {
    val isTopLevel = node.parent?.type == MarkdownElementTypes.MARKDOWN_FILE
    val targetColumn =
        if (isTopLevel) {
            4
        } else {
            var minTotalColumn = Int.MAX_VALUE
            for (child in node.children) {
                if (child.type == MarkdownTokenTypes.CODE_LINE) {
                    val line = child.getTextInNode(content).toString()
                    if (line.isNotBlank()) {
                        val lineStart = lineStartOffset(content, child.startOffset)
                        val childColumn = visualColumn(content, lineStart, child.startOffset)
                        val totalIndent = childColumn + leadingSpaceColumns(line, childColumn)
                        if (totalIndent < minTotalColumn) {
                            minTotalColumn = totalIndent
                        }
                    }
                }
            }
            if (minTotalColumn == Int.MAX_VALUE) 4 else minTotalColumn
        }

    val sb = StringBuilder()
    for (child in node.children) {
        when (child.type) {
            MarkdownTokenTypes.CODE_LINE -> {
                val line = child.getTextInNode(content).toString()
                val lineStart = lineStartOffset(content, child.startOffset)
                val childColumn = visualColumn(content, lineStart, child.startOffset)
                val indentToStrip = (targetColumn - childColumn).coerceAtLeast(0)
                sb.append(stripLeadingColumns(line, indentToStrip, childColumn))
            }

            MarkdownTokenTypes.EOL -> sb.append('\n')
        }
    }
    val code = sb.toString().removeSuffix("\r\n").removeSuffix("\n")
    return ParsedCodeBlock(code = code, language = null)
}

@Composable
private fun LitHubMarkdownCodeBlock(
    content: String,
    node: ASTNode,
    isFence: Boolean,
    bleedHorizontal: Dp,
    edgeHorizontalPadding: Dp,
) {
    val parsed =
        remember(content, node, isFence) {
            if (isFence) parseCodeFenceNode(content, node) else parseCodeBlockNode(content, node)
        }
    val extended = LitHubTheme.extendedColors
    val codeTheme = LocalCodeTheme.current
    val context = LocalContext.current
    val haptics = rememberLitHubHaptics()
    var copied by remember(parsed.code) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800L)
            copied = false
        }
    }
    val resolvedLanguage =
        remember(parsed.language) {
            parsed.language?.let { lang ->
                LitHubSyntaxHighlighter.inferLanguage(lang).ifEmpty { lang }
            }
        }
    val previewInfo =
        remember(parsed.code) {
            computeCodeBlockPreviewInfo(parsed.code)
        }
    val totalLineCount = previewInfo.totalLineCount
    val isTruncatable = previewInfo.isTruncatable
    var showAllLines by remember(parsed.code) { mutableStateOf(false) }
    val activeCode =
        remember(parsed.code, previewInfo, showAllLines) {
            selectCodeBlockSliceForHighlighting(
                code = parsed.code,
                previewInfo = previewInfo,
                showAllLines = showAllLines,
            )
        }
    val cachedHighlight =
        remember(activeCode, resolvedLanguage, extended.isDark, codeTheme) {
            if (activeCode.isEmpty()) {
                AnnotatedString("")
            } else {
                LitHubSyntaxHighlighter.getCachedHighlightedCode(
                    code = activeCode,
                    language = resolvedLanguage,
                    isDark = extended.isDark,
                    codeTheme = codeTheme,
                )
            }
        }
    val plainText = remember(activeCode) { AnnotatedString(activeCode) }
    val highlighted by produceState(
        initialValue = cachedHighlight ?: plainText,
        activeCode,
        resolvedLanguage,
        extended.isDark,
        codeTheme,
    ) {
        if (cachedHighlight != null) {
            value = cachedHighlight
            return@produceState
        }
        value = plainText
        if (activeCode.isNotEmpty()) {
            value =
                withContext(Dispatchers.Default) {
                    LitHubSyntaxHighlighter.highlightCode(
                        code = activeCode,
                        language = resolvedLanguage,
                        isDark = extended.isDark,
                        codeTheme = codeTheme,
                    )
                }
        }
    }

    val isFullBleed = bleedHorizontal > 0.dp
    val contentHorizontalPad = if (isFullBleed) edgeHorizontalPadding else 12.dp
    val hasLanguage = !parsed.language.isNullOrBlank()
    val isSingleLine = !parsed.code.contains('\n')
    val displayedText = cachedHighlight ?: highlighted

    val containerModifier =
        if (isFullBleed) {
            Modifier
                .fillMaxWidth()
                .bleedHorizontal(bleedHorizontal)
                .clip(RectangleShape)
                .background(extended.codeWell, RectangleShape)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(NestedCodeBlockShape)
                .background(extended.codeWell, NestedCodeBlockShape)
                .border(0.5.dp, extended.hairline, NestedCodeBlockShape)
        }

    @Composable
    fun CopyCodeButton() {
        LitHubTouchTarget(
            onClick = {
                if (copySensitiveTextToClipboard(context, "code", parsed.code).copied) {
                    haptics.confirm()
                    copied = true
                }
            },
            enabled = parsed.code.isNotEmpty(),
            shape = CopyButtonShape,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val copiedText =
                    stringResource(com.lithub.android.core.designsystem.R.string.designsystem_markdown_copied)
                Icon(
                    imageVector = if (copied) LitHubIcons.Check else LitHubIcons.ContentCopy,
                    contentDescription =
                        if (copied) {
                            null
                        } else {
                            stringResource(
                                com.lithub.android.core.designsystem.R.string.designsystem_markdown_copy_code,
                            )
                        },
                    modifier = Modifier.size(16.dp),
                    tint = if (copied) extended.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (copied) {
                    LitHubLiveRegionText(
                        text = copiedText,
                        style = LitHubMonoMetaTextStyle,
                        color = extended.emerald,
                        maxLines = 1,
                    )
                }
            }
        }
    }

    Column(modifier = containerModifier) {
        if (isFullBleed) {
            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
        }
        if (hasLanguage) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = contentHorizontalPad, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = parsed.language.orEmpty(),
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                CopyCodeButton()
            }
            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
            val codeTextStyle = LitHubTheme.codeTextStyle
            val wrapCode = LocalCodeWordWrapDefault.current
            val codeContentModifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = contentHorizontalPad,
                        vertical = if (isFullBleed) 12.dp else 10.dp,
                    )
            if (wrapCode) {
                Box(modifier = codeContentModifier) {
                    SelectionContainer {
                        Text(
                            text = displayedText,
                            style = codeTextStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            softWrap = true,
                        )
                    }
                }
            } else {
                LitHubFreePanInlineCodeViewport(modifier = codeContentModifier) {
                    SelectionContainer {
                        Text(
                            text = displayedText,
                            style = codeTextStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            softWrap = false,
                        )
                    }
                }
            }
        } else {
            val codeTextStyle = LitHubTheme.codeTextStyle
            val wrapCode = LocalCodeWordWrapDefault.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = if (isSingleLine) Alignment.CenterVertically else Alignment.Top,
            ) {
                val codeContentModifier =
                    Modifier
                        .weight(1f)
                        .padding(
                            start = contentHorizontalPad,
                            top = if (isFullBleed) 12.dp else 10.dp,
                            bottom = if (isFullBleed) 12.dp else 10.dp,
                            end = 8.dp,
                        )
                if (wrapCode) {
                    Box(modifier = codeContentModifier) {
                        SelectionContainer {
                            Text(
                                text = displayedText,
                                style = codeTextStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                softWrap = true,
                            )
                        }
                    }
                } else {
                    LitHubFreePanInlineCodeViewport(modifier = codeContentModifier) {
                        SelectionContainer {
                            Text(
                                text = displayedText,
                                style = codeTextStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                softWrap = false,
                            )
                        }
                    }
                }
                Box(
                    modifier =
                        Modifier.padding(
                            top = if (isSingleLine) 4.dp else 6.dp,
                            bottom = if (isSingleLine) 4.dp else 6.dp,
                            end = (contentHorizontalPad - 6.dp).coerceAtLeast(4.dp),
                        ),
                ) {
                    CopyCodeButton()
                }
            }
        }
        if (isTruncatable) {
            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { showAllLines = !showAllLines }
                        .padding(horizontal = contentHorizontalPad, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text =
                        if (showAllLines) {
                            stringResource(
                                com.lithub.android.core.designsystem.R.string.designsystem_markdown_show_less,
                            )
                        } else {
                            stringResource(
                                com.lithub.android.core.designsystem.R.string.designsystem_markdown_show_all_lines,
                                totalLineCount,
                            )
                        },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
        if (isFullBleed) {
            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
        }
    }
}

internal const val CODE_BLOCK_INITIAL_MAX_LINES = 120

internal data class CodeBlockPreviewInfo(
    val totalLineCount: Int,
    val previewEndOffset: Int,
    val isTruncatable: Boolean,
)

internal fun computeCodeBlockPreviewInfo(
    code: String,
    maxLines: Int = CODE_BLOCK_INITIAL_MAX_LINES,
): CodeBlockPreviewInfo {
    if (code.isEmpty()) {
        return CodeBlockPreviewInfo(
            totalLineCount = 0,
            previewEndOffset = -1,
            isTruncatable = false,
        )
    }
    var lineCount = 1
    var cutOffset = -1
    var idx = 0
    while (idx < code.length) {
        if (code[idx] == '\n') {
            if (lineCount == maxLines) {
                cutOffset = idx
            }
            lineCount++
        }
        idx++
    }
    val isTruncatable = cutOffset >= 0 && lineCount > maxLines
    return CodeBlockPreviewInfo(
        totalLineCount = lineCount,
        previewEndOffset = cutOffset,
        isTruncatable = isTruncatable,
    )
}

internal fun selectCodeBlockSliceForHighlighting(
    code: String,
    previewInfo: CodeBlockPreviewInfo,
    showAllLines: Boolean,
): String =
    if (previewInfo.isTruncatable && !showAllLines) {
        code.substring(0, previewInfo.previewEndOffset)
    } else {
        code
    }

private const val TABLE_WIDTH_SAMPLE_ROWS = 6
private const val TABLE_INITIAL_MAX_ROWS = 50
private const val MAX_IMAGE_LAYOUT_CACHE_ENTRIES = 256
private const val MAX_SUMMARY_ANNOTATED_CACHE_ENTRIES = 512
internal const val MIN_CACHED_IMAGE_ASPECT_RATIO = 0.1f
internal const val MAX_CACHED_IMAGE_ASPECT_RATIO = 20f
private val DEFAULT_BLOCK_IMAGE_LOADING_HEIGHT = 180.dp
private val DEFAULT_TABLE_SCREENSHOT_LOADING_HEIGHT = 120.dp
private val DEFAULT_BADGE_LOADING_WIDTH = 96.dp
private val DEFAULT_TABLE_BADGE_LOADING_WIDTH = 72.dp
private val IMAGE_ERROR_CARD_MIN_TOUCH_SIZE = 48.dp
private val IMAGE_ERROR_CARD_BLOCK_MIN_HEIGHT = 96.dp
private val IMAGE_ERROR_ICON_SIZE = 24.dp
private val IMAGE_ERROR_COMPACT_ICON_SIZE = 20.dp
private val IMAGE_ERROR_RETRY_ICON_SIZE = 16.dp
private val IMAGE_ERROR_CARD_PADDING = 16.dp
private val IMAGE_ERROR_COMPACT_PADDING = 10.dp
private val IMAGE_ERROR_BORDER_WIDTH = 1.dp
private val INLINE_ERROR_MAX_ICON_SIZE = 20.dp
private const val INLINE_ERROR_ICON_SCALE = 0.6f
private const val IMAGE_ERROR_ICON_ALPHA = 0.72f
private const val BLOCK_BADGE_MAX_WIDTH_DP = 380f
private const val TABLE_BADGE_MAX_WIDTH_DP = 200f

@Immutable
internal data class CachedImageLayoutMeta(
    val isBadge: Boolean = false,
    val badgeHeightDp: Float? = null,
    val isIcon: Boolean = false,
    val smallWidthDp: Float? = null,
    val aspectRatio: Float? = null,
)

internal fun clampImageAspectRatio(aspectRatio: Float?): Float? {
    if (aspectRatio == null || !aspectRatio.isFinite() || aspectRatio <= 0f) return null
    return aspectRatio.coerceIn(MIN_CACHED_IMAGE_ASPECT_RATIO, MAX_CACHED_IMAGE_ASPECT_RATIO)
}

internal fun sanitizeImageAspectRatio(
    width: Float,
    height: Float,
): Float? {
    val hasValidWidth = width.isFinite() && width > 0f
    val hasValidHeight = height.isFinite() && height > 0f
    return if (hasValidWidth && hasValidHeight) clampImageAspectRatio(width / height) else null
}

private val imageLayoutCacheLock = Any()
private val imageLayoutMetaCache =
    object : LinkedHashMap<String, CachedImageLayoutMeta>(
        MAX_IMAGE_LAYOUT_CACHE_ENTRIES,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedImageLayoutMeta>?): Boolean =
            size > MAX_IMAGE_LAYOUT_CACHE_ENTRIES
    }

internal fun getCachedImageLayoutMeta(url: String): CachedImageLayoutMeta? =
    synchronized(imageLayoutCacheLock) { imageLayoutMetaCache[url] }

internal fun putCachedImageLayoutMeta(
    url: String,
    meta: CachedImageLayoutMeta,
) {
    val sanitized = meta.copy(aspectRatio = clampImageAspectRatio(meta.aspectRatio))
    synchronized(imageLayoutCacheLock) {
        val existing = imageLayoutMetaCache[url]
        imageLayoutMetaCache[url] =
            if (existing != null && sanitized.aspectRatio == null && existing.aspectRatio != null) {
                sanitized.copy(aspectRatio = existing.aspectRatio)
            } else {
                sanitized
            }
    }
}

internal fun recordCachedImageAspectRatio(
    url: String,
    aspectRatio: Float,
) {
    val clamped = clampImageAspectRatio(aspectRatio) ?: return
    synchronized(imageLayoutCacheLock) {
        val existing = imageLayoutMetaCache[url]
        imageLayoutMetaCache[url] =
            existing?.copy(aspectRatio = clamped) ?: CachedImageLayoutMeta(aspectRatio = clamped)
    }
}

internal fun clearImageLayoutMetaCacheForTesting() {
    synchronized(imageLayoutCacheLock) {
        imageLayoutMetaCache.clear()
    }
}

private data class SummaryAnnotatedCacheKey(
    val markdown: String,
    val linkColor: ULong,
    val codeBackground: ULong,
)

private val summaryAnnotatedCacheLock = Any()
private val summaryAnnotatedCache =
    object : LinkedHashMap<SummaryAnnotatedCacheKey, AnnotatedString>(
        MAX_SUMMARY_ANNOTATED_CACHE_ENTRIES,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<SummaryAnnotatedCacheKey, AnnotatedString>?,
        ): Boolean = size > MAX_SUMMARY_ANNOTATED_CACHE_ENTRIES
    }

private fun getCachedSummaryAnnotatedString(
    summaryMarkdown: String,
    linkColor: Color,
    codeBackground: Color,
): AnnotatedString {
    val key = SummaryAnnotatedCacheKey(summaryMarkdown, linkColor.value, codeBackground.value)
    synchronized(summaryAnnotatedCacheLock) {
        summaryAnnotatedCache[key]?.let { return it }
    }
    val built =
        buildSummaryAnnotatedString(
            summaryMarkdown = summaryMarkdown,
            linkColor = linkColor,
            codeBackground = codeBackground,
        )
    synchronized(summaryAnnotatedCacheLock) {
        summaryAnnotatedCache[key] = built
    }
    return built
}

private fun buildCellSegmentAnnotatedMap(
    cell: ParsedTableCell,
    linkColor: Color,
    codeBackground: Color,
): Map<String, AnnotatedString> {
    if (cell.segments.isEmpty()) return emptyMap()
    var map: MutableMap<String, AnnotatedString>? = null
    for (seg in cell.segments) {
        if (seg is TableCellSegment.Text) {
            val out = map ?: HashMap<String, AnnotatedString>(2).also { map = it }
            out[seg.markdown] =
                getCachedSummaryAnnotatedString(
                    summaryMarkdown = seg.markdown,
                    linkColor = linkColor,
                    codeBackground = codeBackground,
                )
        }
    }
    return map ?: emptyMap()
}

private val MIN_TABLE_COLUMN_WIDTH = 56.dp
private val MAX_TABLE_COLUMN_WIDTH = 260.dp
private val TABLE_CELL_H_PADDING = 12.dp
private val TABLE_CELL_V_PADDING = 8.dp
private val TABLE_ICON_HEIGHT = 18.dp
private val TABLE_BADGE_HEIGHT = 22.dp
private val TABLE_LARGE_BADGE_HEIGHT = 28.dp
private val TABLE_SCREENSHOT_WIDTH = 168.dp
private val TABLE_SCREENSHOT_MAX_HEIGHT = 360.dp
private const val IMAGE_SIZE_HINT_WIDTH_PARAM = "lh-w"
private const val IMAGE_SIZE_HINT_HEIGHT_PARAM = "lh-h"

@Immutable
internal data class MarkdownImageSizeHint(
    val widthDp: Int? = null,
    val heightDp: Int? = null,
) {
    val isCompactBadge: Boolean
        get() = heightDp != null && heightDp in 1..44 && (widthDp == null || widthDp > heightDp)

    val isCompactIcon: Boolean
        get() =
            (widthDp != null && widthDp <= 64 && (heightDp == null || heightDp <= 64)) ||
                (heightDp != null && heightDp <= 28 && widthDp == null)
}

private val HTML_PX_DIM_REGEX = Regex("""^(\d+(?:\.\d+)?)\s*(?:px)?$""", RegexOption.IGNORE_CASE)
private val IMAGE_HINT_FRAGMENT_REGEX =
    Regex(
        """#lh-(?:w=\d+(?:&lh-h=\d+)?|h=\d+)$""",
    )
private val IMAGE_HINT_WIDTH_REGEX = Regex("""\blh-w=(\d+)\b""")
private val IMAGE_HINT_HEIGHT_REGEX = Regex("""\blh-h=(\d+)\b""")

internal fun parseHtmlImageDimensionPx(raw: String?): Int? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val match = HTML_PX_DIM_REGEX.matchEntire(trimmed) ?: return null
    val value = match.groupValues[1].toFloatOrNull() ?: return null
    if (!value.isFinite() || value <= 0f || value > 4096f) return null
    return value.toInt().coerceAtLeast(1)
}

internal fun appendImageSizeHintFragment(
    url: String,
    attrs: String,
): String {
    if (url.isEmpty() || url.contains('#')) return url
    val w = parseHtmlImageDimensionPx(extractHtmlAttr(attrs, "width"))
    val h = parseHtmlImageDimensionPx(extractHtmlAttr(attrs, "height"))
    if (w == null && h == null) return url
    val parts =
        buildList {
            if (w != null) add("$IMAGE_SIZE_HINT_WIDTH_PARAM=$w")
            if (h != null) add("$IMAGE_SIZE_HINT_HEIGHT_PARAM=$h")
        }
    return "$url#${parts.joinToString("&")}"
}

internal fun extractImageSizeHint(rawUrl: String): Pair<String, MarkdownImageSizeHint?> {
    val trimmed = rawUrl.trim()
    val match = IMAGE_HINT_FRAGMENT_REGEX.find(trimmed) ?: return trimmed to null
    val fragment = match.value
    val w =
        IMAGE_HINT_WIDTH_REGEX
            .find(fragment)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()
    val h =
        IMAGE_HINT_HEIGHT_REGEX
            .find(fragment)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()
    val cleanUrl = trimmed.removeRange(match.range)
    if (w == null && h == null) return cleanUrl to null
    return cleanUrl to MarkdownImageSizeHint(widthDp = w, heightDp = h)
}

private fun isLargeShieldsBadgeUrl(url: String): Boolean = url.contains("style=for-the-badge", ignoreCase = true)

internal enum class TableCellImageKind {
    ICON,
    BADGE,
    SCREENSHOT,
}

internal fun classifyTableCellImage(
    image: ParsedTableImage,
    cellHasText: Boolean,
): TableCellImageKind {
    val url = image.url.trim()
    val lower = url.lowercase()
    val path = lower.substringBefore('?').substringBefore('#')
    val hint = image.sizeHint
    if (hint != null) {
        if (hint.isCompactIcon) return TableCellImageKind.ICON
        if (hint.isCompactBadge) return TableCellImageKind.BADGE
    }
    if (
        lower.contains("shields.io") ||
        lower.contains("badgen.net") ||
        lower.contains("forthebadge.com") ||
        lower.contains("badge") ||
        lower.contains("travis-ci") ||
        lower.contains("codecov.io") ||
        lower.contains("coveralls.io")
    ) {
        return TableCellImageKind.BADGE
    }
    if (
        cellHasText ||
        path.endsWith(".ico") ||
        lower.contains("review-comment-icons") ||
        lower.contains("pre-merge-checks") ||
        lower.contains("coderabbit_public_assets") ||
        lower.contains("favicon") ||
        lower.contains("/icons/") ||
        lower.contains("octicon") ||
        lower.contains("emoji")
    ) {
        return TableCellImageKind.ICON
    }
    val isRasterOrVectorGraphic =
        path.endsWith(".png") ||
            path.endsWith(".jpg") ||
            path.endsWith(".jpeg") ||
            path.endsWith(".webp") ||
            path.endsWith(".gif") ||
            path.endsWith(".avif") ||
            path.endsWith(".svg")
    val isGitHubAttachment =
        lower.contains("user-attachments/assets/") ||
            lower.contains("githubusercontent.com/")
    return if (isRasterOrVectorGraphic || isGitHubAttachment) {
        TableCellImageKind.SCREENSHOT
    } else {
        TableCellImageKind.ICON
    }
}

internal enum class MarkdownTableAlignment {
    START,
    CENTER,
    END,
}

@Immutable
internal data class ParsedTableImage(
    val alt: String,
    val url: String,
    val linkUrl: String? = null,
    val sizeHint: MarkdownImageSizeHint? = null,
)

internal sealed interface TableCellSegment {
    @Immutable
    data class Text(
        val markdown: String,
    ) : TableCellSegment

    @Immutable
    data class Image(
        val image: ParsedTableImage,
    ) : TableCellSegment
}

@Immutable
internal data class ParsedTableCell(
    val rawMarkdown: String,
    val textMarkdown: String,
    val plainText: String,
    val images: List<ParsedTableImage>,
    val segments: List<TableCellSegment> = emptyList(),
)

@Immutable
internal data class ParsedMarkdownTable(
    val headers: List<ParsedTableCell>,
    val alignments: List<MarkdownTableAlignment>,
    val rows: List<List<ParsedTableCell>>,
)

private val TABLE_CELL_IMAGE_REGEX =
    Regex(
        """\[!\[([^\]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)]\(([^)\s]+)(?:\s+"[^"]*")?\)|!\[([^\]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)""",
    )

internal fun parseTableCell(rawCell: String): ParsedTableCell {
    val unescaped = rawCell.replace("\\|", "|").trim()
    val images = mutableListOf<ParsedTableImage>()
    val segments = mutableListOf<TableCellSegment>()
    var cursor = 0
    val textBuilder = StringBuilder()

    for (match in TABLE_CELL_IMAGE_REGEX.findAll(unescaped)) {
        if (match.range.first > cursor) {
            val rawText = unescaped.substring(cursor, match.range.first)
            val collapsed = rawText.replace(WHITESPACE_COLLAPSE_REGEX, " ").trim()
            if (collapsed.isNotEmpty()) {
                segments += TableCellSegment.Text(collapsed)
                if (textBuilder.isNotEmpty()) textBuilder.append(' ')
                textBuilder.append(collapsed)
            }
        }
        val image =
            if (match.groupValues[2].isNotEmpty()) {
                val (cleanUrl, sizeHint) = extractImageSizeHint(match.groupValues[2])
                ParsedTableImage(
                    alt = match.groupValues[1].trim(),
                    url = cleanUrl,
                    linkUrl = match.groupValues[3].trim(),
                    sizeHint = sizeHint,
                )
            } else {
                val (cleanUrl, sizeHint) = extractImageSizeHint(match.groupValues[5])
                ParsedTableImage(
                    alt = match.groupValues[4].trim(),
                    url = cleanUrl,
                    sizeHint = sizeHint,
                )
            }
        images += image
        segments += TableCellSegment.Image(image)
        cursor = match.range.last + 1
    }
    if (cursor < unescaped.length) {
        val rawTail = unescaped.substring(cursor)
        val collapsed = rawTail.replace(WHITESPACE_COLLAPSE_REGEX, " ").trim()
        if (collapsed.isNotEmpty()) {
            segments += TableCellSegment.Text(collapsed)
            if (textBuilder.isNotEmpty()) textBuilder.append(' ')
            textBuilder.append(collapsed)
        }
    }

    val textMarkdown = textBuilder.toString().replace(WHITESPACE_COLLAPSE_REGEX, " ").trim()
    val plainText = stripInlineMarkdownToPlain(textMarkdown)
    return ParsedTableCell(
        rawMarkdown = unescaped,
        textMarkdown = textMarkdown,
        plainText = plainText,
        images = images,
        segments = segments,
    )
}

private fun stripInlineMarkdownToPlain(markdown: String): String =
    markdown
        .replace(MD_LINK_REGEX, "$1")
        .replace(MD_BOLD_STAR_REGEX, "$1")
        .replace(MD_BOLD_UNDERSCORE_REGEX, "$1")
        .replace(MD_INLINE_CODE_STRIP_REGEX, "$1")
        .replace(MD_STRIKE_STRIP_REGEX, "$1")
        .replace(MD_ITALIC_STAR_REGEX, "$1")
        .replace(WHITESPACE_COLLAPSE_REGEX, " ")
        .trim()

internal fun parseTableAlignments(separatorLine: String): List<MarkdownTableAlignment> {
    val trimmed = separatorLine.trim().removePrefix("|").removeSuffix("|")
    if (trimmed.isEmpty()) return emptyList()
    return trimmed.split('|').map { segment ->
        val token = segment.trim()
        when {
            token.startsWith(":") && token.endsWith(":") -> MarkdownTableAlignment.CENTER
            token.endsWith(":") -> MarkdownTableAlignment.END
            else -> MarkdownTableAlignment.START
        }
    }
}

internal fun parseGfmTableNode(
    content: String,
    node: ASTNode,
): ParsedMarkdownTable {
    var headers: List<ParsedTableCell> = emptyList()
    var alignments: List<MarkdownTableAlignment> = emptyList()
    val rows = mutableListOf<List<ParsedTableCell>>()

    for (child in node.children) {
        when (child.type) {
            GFMElementTypes.HEADER -> {
                headers =
                    child.children
                        .filter { it.type == GFMTokenTypes.CELL }
                        .map { parseTableCell(it.getTextInNode(content).toString()) }
            }

            GFMTokenTypes.TABLE_SEPARATOR -> {
                alignments = parseTableAlignments(child.getTextInNode(content).toString())
            }

            GFMElementTypes.ROW -> {
                rows +=
                    child.children
                        .filter { it.type == GFMTokenTypes.CELL }
                        .map { parseTableCell(it.getTextInNode(content).toString()) }
            }
        }
    }

    val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
    if (colCount == 0) {
        return ParsedMarkdownTable(emptyList(), emptyList(), emptyList())
    }
    val emptyCell = ParsedTableCell("", "", "", emptyList())
    val normalizedHeaders =
        if (headers.isEmpty()) {
            emptyList()
        } else {
            headers + List((colCount - headers.size).coerceAtLeast(0)) { emptyCell }
        }
    val normalizedAlignments =
        List(colCount) { idx ->
            alignments.getOrElse(idx) { MarkdownTableAlignment.START }
        }
    val normalizedRows =
        rows.map { row ->
            if (row.size < colCount) row + List(colCount - row.size) { emptyCell } else row.take(colCount)
        }
    return ParsedMarkdownTable(
        headers = normalizedHeaders,
        alignments = normalizedAlignments,
        rows = normalizedRows,
    )
}

@Composable
private fun LitHubMarkdownTable(
    content: String,
    node: ASTNode,
    style: TextStyle,
    bleedHorizontal: Dp = 0.dp,
    edgeHorizontalPadding: Dp = TABLE_CELL_H_PADDING,
) {
    val table = remember(content, node) { parseGfmTableNode(content, node) }
    val colCount = maxOf(table.headers.size, table.rows.maxOfOrNull { it.size } ?: 0)
    if (colCount == 0) return

    val extended = LitHubTheme.extendedColors
    val linkColor = MaterialTheme.colorScheme.primary
    val uriHandler = LocalUriHandler.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val headerStyle = remember(style) { style.copy(fontWeight = FontWeight.SemiBold) }

    var showAllRows by remember(table) { mutableStateOf(false) }
    val hasMoreRows = table.rows.size > TABLE_INITIAL_MAX_ROWS
    val visibleRowCount = if (hasMoreRows && !showAllRows) TABLE_INITIAL_MAX_ROWS else table.rows.size
    val visibleRows =
        remember(table.rows, visibleRowCount) {
            if (visibleRowCount == table.rows.size) table.rows else table.rows.take(visibleRowCount)
        }

    val tableInlineCodeBg = Color.Black.copy(alpha = if (extended.isDark) 0.28f else 0.05f)
    val headerAnnotated =
        remember(table.headers, linkColor, tableInlineCodeBg) {
            table.headers.map { cell ->
                buildCellSegmentAnnotatedMap(cell, linkColor, tableInlineCodeBg)
            }
        }
    val visibleRowAnnotated =
        remember(visibleRows, linkColor, tableInlineCodeBg) {
            visibleRows.map { row ->
                row.map { cell ->
                    buildCellSegmentAnnotatedMap(cell, linkColor, tableInlineCodeBg)
                }
            }
        }
    val hasVisibleHeader =
        remember(table.headers) {
            table.headers.any { it.textMarkdown.isNotEmpty() || it.images.isNotEmpty() }
        }

    val naturalWidths =
        remember(
            table.headers,
            visibleRows,
            headerAnnotated,
            visibleRowAnnotated,
            hasVisibleHeader,
            style,
            headerStyle,
            density,
            edgeHorizontalPadding,
        ) {
            val sampleRowCount = minOf(visibleRows.size, TABLE_WIDTH_SAMPLE_ROWS)
            List(colCount) { col ->
                val startPad = if (col == 0) edgeHorizontalPadding else TABLE_CELL_H_PADDING
                val endPad = if (col == colCount - 1) edgeHorizontalPadding else TABLE_CELL_H_PADDING
                var maxCellWidth = MIN_TABLE_COLUMN_WIDTH

                fun consider(
                    cell: ParsedTableCell,
                    segmentAnnotated: Map<String, AnnotatedString>,
                    cellStyle: TextStyle,
                ) {
                    val hasText = segmentAnnotated.isNotEmpty()
                    val textWidth =
                        segmentAnnotated.values.fold(0.dp) { acc, annotated ->
                            acc +
                                with(density) {
                                    textMeasurer
                                        .measure(
                                            text = annotated,
                                            style = cellStyle,
                                            maxLines = 1,
                                            softWrap = false,
                                        ).size.width
                                        .toDp()
                                }
                        }
                    val hasScreenshot =
                        !hasText &&
                            cell.images.any { img ->
                                classifyTableCellImage(img, cellHasText = false) == TableCellImageKind.SCREENSHOT
                            }
                    val imagesWidth =
                        if (hasScreenshot) {
                            TABLE_SCREENSHOT_WIDTH
                        } else {
                            cell.images.fold(0.dp) { acc, img ->
                                val hintW = img.sizeHint?.widthDp?.dp
                                if (hintW != null) {
                                    acc + hintW.coerceAtMost(MAX_TABLE_COLUMN_WIDTH)
                                } else {
                                    when (classifyTableCellImage(img, cellHasText = hasText)) {
                                        TableCellImageKind.BADGE -> acc + 96.dp
                                        TableCellImageKind.ICON -> acc + 22.dp
                                        TableCellImageKind.SCREENSHOT -> acc + TABLE_SCREENSHOT_WIDTH
                                    }
                                }
                            }
                        }
                    val elementCount = cell.segments.size
                    val gap = if (elementCount > 1) 4.dp * (elementCount - 1) else 0.dp
                    val cellWidth = textWidth + imagesWidth + gap + startPad + endPad + 6.dp
                    if (cellWidth > maxCellWidth) {
                        maxCellWidth = cellWidth
                    }
                }
                if (hasVisibleHeader && col < table.headers.size) {
                    consider(table.headers[col], headerAnnotated[col], headerStyle)
                }
                for (rowIdx in 0 until sampleRowCount) {
                    if (maxCellWidth >= MAX_TABLE_COLUMN_WIDTH) break
                    val row = visibleRows[rowIdx]
                    if (col < row.size) {
                        consider(row[col], visibleRowAnnotated[rowIdx][col], style)
                    }
                }
                maxCellWidth.coerceIn(MIN_TABLE_COLUMN_WIDTH, MAX_TABLE_COLUMN_WIDTH)
            }
        }

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxWidth()
                .bleedHorizontal(bleedHorizontal)
                .clip(RectangleShape)
                .background(extended.cardSurface, RectangleShape),
    ) {
        val availableWidth = maxWidth
        val naturalTotal = naturalWidths.fold(0.dp) { acc, w -> acc + w }
        val columnWidths =
            remember(naturalWidths, naturalTotal, availableWidth) {
                if (naturalTotal < availableWidth && naturalTotal > 0.dp) {
                    val scale = availableWidth.value / naturalTotal.value
                    naturalWidths.map { (it.value * scale).dp }
                } else {
                    naturalWidths
                }
            }
        val totalWidth =
            remember(columnWidths) {
                columnWidths.fold(0.dp) { acc, w -> acc + w }
            }
        val headerBg =
            MaterialTheme.colorScheme.surfaceContainerLow.copy(
                alpha = if (extended.isDark) 0.5f else 0.7f,
            )

        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
            ) {
                if (hasVisibleHeader) {
                    MarkdownTableRowView(
                        cells = table.headers,
                        segmentAnnotatedCells = headerAnnotated,
                        columnWidths = columnWidths,
                        alignments = table.alignments,
                        totalWidth = totalWidth,
                        textStyle = headerStyle,
                        backgroundColor = headerBg,
                        dividerColor = extended.hairline,
                        uriHandler = uriHandler,
                        edgeHorizontalPadding = edgeHorizontalPadding,
                    )
                    HorizontalDivider(
                        modifier = Modifier.width(totalWidth),
                        thickness = 0.5.dp,
                        color = extended.hairline,
                    )
                }
                visibleRows.forEachIndexed { rowIndex, rowCells ->
                    MarkdownTableRowView(
                        cells = rowCells,
                        segmentAnnotatedCells = visibleRowAnnotated[rowIndex],
                        columnWidths = columnWidths,
                        alignments = table.alignments,
                        totalWidth = totalWidth,
                        textStyle = style,
                        backgroundColor = Color.Transparent,
                        dividerColor = extended.hairline,
                        uriHandler = uriHandler,
                        edgeHorizontalPadding = edgeHorizontalPadding,
                    )
                    if (rowIndex < visibleRows.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.width(totalWidth),
                            thickness = 0.5.dp,
                            color = extended.hairline,
                        )
                    }
                }
            }
            if (hasMoreRows && !showAllRows) {
                HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { showAllRows = true }
                            .padding(horizontal = edgeHorizontalPadding, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text =
                            stringResource(
                                com.lithub.android.core.designsystem.R.string.designsystem_markdown_show_all_rows,
                                table.rows.size,
                            ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
        }
    }
}

@Composable
private fun MarkdownTableRowView(
    cells: List<ParsedTableCell>,
    segmentAnnotatedCells: List<Map<String, AnnotatedString>>,
    columnWidths: List<Dp>,
    alignments: List<MarkdownTableAlignment>,
    totalWidth: Dp,
    textStyle: TextStyle,
    backgroundColor: Color,
    dividerColor: Color,
    uriHandler: UriHandler,
    edgeHorizontalPadding: Dp = TABLE_CELL_H_PADDING,
) {
    Row(
        modifier =
            Modifier
                .width(totalWidth)
                .background(backgroundColor)
                .drawBehind {
                    val strokePx = 0.5.dp.toPx()
                    var xPx = 0f
                    for (i in 0 until columnWidths.lastIndex) {
                        xPx += columnWidths[i].toPx()
                        drawLine(
                            color = dividerColor,
                            start = Offset(xPx, 0f),
                            end = Offset(xPx, size.height),
                            strokeWidth = strokePx,
                        )
                    }
                },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cells.forEachIndexed { colIndex, cell ->
            val alignment = alignments.getOrElse(colIndex) { MarkdownTableAlignment.START }
            val textAlign =
                when (alignment) {
                    MarkdownTableAlignment.START -> TextAlign.Start
                    MarkdownTableAlignment.CENTER -> TextAlign.Center
                    MarkdownTableAlignment.END -> TextAlign.End
                }
            val startPad = if (colIndex == 0) edgeHorizontalPadding else TABLE_CELL_H_PADDING
            val endPad = if (colIndex == cells.lastIndex) edgeHorizontalPadding else TABLE_CELL_H_PADDING
            val segmentAnnotated = segmentAnnotatedCells.getOrNull(colIndex).orEmpty()
            val hasText = segmentAnnotated.isNotEmpty()
            val cellPadding =
                Modifier
                    .width(columnWidths[colIndex])
                    .padding(
                        start = startPad,
                        end = endPad,
                        top = TABLE_CELL_V_PADDING,
                        bottom = TABLE_CELL_V_PADDING,
                    )
            val orderedSegments =
                cell.segments.ifEmpty {
                    buildList {
                        cell.images.forEach { add(TableCellSegment.Image(it)) }
                        if (cell.textMarkdown.isNotEmpty()) {
                            add(TableCellSegment.Text(cell.textMarkdown))
                        }
                    }
                }
            val boxAlignment =
                when (alignment) {
                    MarkdownTableAlignment.START -> Alignment.CenterStart
                    MarkdownTableAlignment.CENTER -> Alignment.Center
                    MarkdownTableAlignment.END -> Alignment.CenterEnd
                }
            val singleSegment = if (orderedSegments.size == 1) orderedSegments[0] else null
            if (singleSegment is TableCellSegment.Text) {
                val annotated = segmentAnnotated[singleSegment.markdown]
                Box(
                    modifier = cellPadding,
                    contentAlignment = boxAlignment,
                ) {
                    if (annotated != null) {
                        CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                            Text(
                                text = annotated,
                                style = textStyle,
                                textAlign = textAlign,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            } else if (singleSegment is TableCellSegment.Image) {
                Box(
                    modifier = cellPadding,
                    contentAlignment = boxAlignment,
                ) {
                    TableCellImage(
                        image = singleSegment.image,
                        kind = classifyTableCellImage(singleSegment.image, cellHasText = hasText),
                        fallbackStyle = textStyle,
                        uriHandler = uriHandler,
                    )
                }
            } else {
                FlowRow(
                    modifier = cellPadding,
                    horizontalArrangement =
                        Arrangement.spacedBy(
                            space = 4.dp,
                            alignment =
                                when (alignment) {
                                    MarkdownTableAlignment.START -> Alignment.Start
                                    MarkdownTableAlignment.CENTER -> Alignment.CenterHorizontally
                                    MarkdownTableAlignment.END -> Alignment.End
                                },
                        ),
                    verticalArrangement =
                        Arrangement.spacedBy(
                            space = if (!hasText && cell.images.size > 1) 6.dp else 4.dp,
                            alignment = Alignment.CenterVertically,
                        ),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    orderedSegments.forEach { segment ->
                        when (segment) {
                            is TableCellSegment.Image -> {
                                TableCellImage(
                                    image = segment.image,
                                    kind = classifyTableCellImage(segment.image, cellHasText = hasText),
                                    fallbackStyle = textStyle,
                                    uriHandler = uriHandler,
                                )
                            }

                            is TableCellSegment.Text -> {
                                val annotated = segmentAnnotated[segment.markdown]
                                if (annotated != null) {
                                    CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                                        Text(
                                            text = annotated,
                                            style = textStyle,
                                            textAlign = textAlign,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCellImage(
    image: ParsedTableImage,
    kind: TableCellImageKind,
    fallbackStyle: TextStyle,
    uriHandler: UriHandler,
) {
    val context = LocalContext.current
    val isDark = LitHubTheme.extendedColors.isDark
    val svgAdaptationMode = LocalSvgAdaptationMode.current
    val imagePreviewer = LocalImagePreviewer.current
    val density = LocalDensity.current
    val iconPx = with(density) { TABLE_ICON_HEIGHT.roundToPx().coerceAtLeast(18) }
    val isAllowedUrl = remember(image.url) { isAllowedRemoteImageUrl(image.url) }
    val isSvg = remember(image.url) { isLikelySvgUrl(image.url) }
    val isLargeBadge = remember(image.url) { isLargeShieldsBadgeUrl(image.url) }
    val cachedMeta = remember(image.url) { getCachedImageLayoutMeta(image.url) }
    var retryKey by remember(image.url) { mutableIntStateOf(0) }
    var loadFailed by remember(image.url) { mutableStateOf(false) }
    var isLoading by remember(image.url, retryKey) { mutableStateOf(true) }
    var cachedAspectRatio by remember(image.url) { mutableStateOf(cachedMeta?.aspectRatio) }
    var resolvedKind by remember(image.url, kind) {
        mutableStateOf(
            when {
                cachedMeta?.isBadge == true -> TableCellImageKind.BADGE
                cachedMeta?.isIcon == true && kind == TableCellImageKind.SCREENSHOT -> TableCellImageKind.ICON
                else -> kind
            },
        )
    }
    var detectedBadgeHeightDp by remember(image.url) {
        mutableStateOf(cachedMeta?.badgeHeightDp?.dp)
    }

    val safeLinkUrl =
        remember(image.linkUrl) {
            image.linkUrl?.takeIf { isAllowedMarkdownUri(it) }
        }
    val imageClickModifier =
        when {
            resolvedKind != TableCellImageKind.SCREENSHOT && safeLinkUrl != null ->
                Modifier.clickable { uriHandler.openUri(safeLinkUrl) }
            imagePreviewer != null ->
                Modifier.clickable {
                    imagePreviewer(
                        MediaPreviewRequest(
                            imageUrl = image.url,
                            title = image.alt.ifBlank { extractMediaTitleFromUrl(image.url) },
                            sourceUrl = safeLinkUrl,
                        ),
                    )
                }
            safeLinkUrl != null -> Modifier.clickable { uriHandler.openUri(safeLinkUrl) }
            else -> Modifier
        }

    if (!isAllowedUrl || loadFailed) {
        MarkdownImageErrorCard(
            alt = image.alt,
            compact = true,
            labelStyle = fallbackStyle,
            onRetry =
                if (isAllowedUrl) {
                    {
                        loadFailed = false
                        isLoading = true
                        retryKey++
                    }
                } else {
                    null
                },
            onLinkClick = safeLinkUrl?.let { url -> { uriHandler.openUri(url) } },
            modifier = Modifier.widthIn(min = IMAGE_ERROR_CARD_MIN_TOUCH_SIZE, max = TABLE_SCREENSHOT_WIDTH),
        )
        return
    }

    val hint = image.sizeHint
    val request =
        remember(image.url, retryKey, context, iconPx, kind, isSvg, hint, isDark, svgAdaptationMode) {
            ImageRequest
                .Builder(context)
                .data(image.url)
                .apply {
                    when {
                        isSvg && hint != null -> size(CoilSize.ORIGINAL)
                        kind == TableCellImageKind.ICON && !isSvg -> size(iconPx, iconPx)
                        isSvg -> size(CoilSize.ORIGINAL)
                        kind == TableCellImageKind.SCREENSHOT -> {
                            size(MARKDOWN_RASTER_MAX_SIZE)
                            precision(Precision.INEXACT)
                        }
                    }
                }.svgDarkModeAdaptation(isDarkTheme = isDark, mode = svgAdaptationMode)
                .crossfade(false)
                .build()
        }
    val defaultBadgeHeight =
        detectedBadgeHeightDp
            ?: if (isLargeBadge) TABLE_LARGE_BADGE_HEIGHT else TABLE_BADGE_HEIGHT
    val aspectForLayout = cachedAspectRatio
    val hasExactImageBounds =
        when {
            hint?.widthDp != null && hint.heightDp != null -> true
            hint?.heightDp != null -> aspectForLayout != null
            hint?.widthDp != null -> aspectForLayout != null
            resolvedKind == TableCellImageKind.SCREENSHOT -> aspectForLayout != null
            resolvedKind == TableCellImageKind.ICON -> true
            else -> false
        }
    val sizeModifier =
        when {
            hint?.widthDp != null && hint.heightDp != null ->
                Modifier.size(
                    width = hint.widthDp.dp.coerceAtMost(TABLE_SCREENSHOT_WIDTH),
                    height = hint.heightDp.dp.coerceAtMost(TABLE_SCREENSHOT_MAX_HEIGHT),
                )

            hint?.heightDp != null -> {
                val maxH = hint.heightDp.dp.coerceAtMost(TABLE_SCREENSHOT_MAX_HEIGHT)
                if (aspectForLayout != null && resolvedKind == TableCellImageKind.SCREENSHOT) {
                    Modifier
                        .widthIn(max = TABLE_SCREENSHOT_WIDTH)
                        .heightIn(max = maxH)
                        .aspectRatio(aspectForLayout)
                } else {
                    Modifier
                        .height(maxH)
                        .widthIn(max = TABLE_SCREENSHOT_WIDTH)
                }
            }

            hint?.widthDp != null -> {
                val maxW = hint.widthDp.dp.coerceAtMost(TABLE_SCREENSHOT_WIDTH)
                val base =
                    Modifier
                        .widthIn(max = maxW)
                        .heightIn(max = TABLE_SCREENSHOT_MAX_HEIGHT)
                if (aspectForLayout != null) base.aspectRatio(aspectForLayout) else base
            }

            resolvedKind == TableCellImageKind.SCREENSHOT -> {
                val base =
                    Modifier
                        .widthIn(max = TABLE_SCREENSHOT_WIDTH)
                        .heightIn(max = TABLE_SCREENSHOT_MAX_HEIGHT)
                if (aspectForLayout != null) base.aspectRatio(aspectForLayout) else base
            }

            resolvedKind == TableCellImageKind.BADGE ->
                Modifier
                    .height(defaultBadgeHeight)
                    .widthIn(min = defaultBadgeHeight, max = TABLE_BADGE_MAX_WIDTH_DP.dp)

            else -> Modifier.size(TABLE_ICON_HEIGHT)
        }
    val loadingFallbackModifier =
        when {
            hint?.heightDp != null -> {
                val maxH = hint.heightDp.dp.coerceAtMost(TABLE_SCREENSHOT_MAX_HEIGHT)
                val fallbackW =
                    when (resolvedKind) {
                        TableCellImageKind.SCREENSHOT -> TABLE_SCREENSHOT_WIDTH
                        TableCellImageKind.BADGE -> DEFAULT_TABLE_BADGE_LOADING_WIDTH
                        TableCellImageKind.ICON -> maxH
                    }
                Modifier.widthIn(max = fallbackW).fillMaxWidth().height(maxH)
            }

            hint?.widthDp != null -> {
                val maxW = hint.widthDp.dp.coerceAtMost(TABLE_SCREENSHOT_WIDTH)
                val fallbackH =
                    when (resolvedKind) {
                        TableCellImageKind.SCREENSHOT -> DEFAULT_TABLE_SCREENSHOT_LOADING_HEIGHT
                        TableCellImageKind.BADGE -> defaultBadgeHeight
                        TableCellImageKind.ICON -> TABLE_ICON_HEIGHT
                    }
                Modifier.width(maxW).height(fallbackH)
            }

            resolvedKind == TableCellImageKind.SCREENSHOT ->
                Modifier
                    .widthIn(max = TABLE_SCREENSHOT_WIDTH)
                    .fillMaxWidth()
                    .height(DEFAULT_TABLE_SCREENSHOT_LOADING_HEIGHT)

            resolvedKind == TableCellImageKind.BADGE -> {
                val badgeW =
                    aspectForLayout
                        ?.let {
                            (defaultBadgeHeight.value * it)
                                .coerceIn(
                                    defaultBadgeHeight.value,
                                    TABLE_BADGE_MAX_WIDTH_DP,
                                ).dp
                        }
                        ?: DEFAULT_TABLE_BADGE_LOADING_WIDTH
                Modifier.width(badgeW).height(defaultBadgeHeight)
            }

            else -> Modifier.size(TABLE_ICON_HEIGHT)
        }
    val contentScale = ContentScale.Fit
    val clipShape =
        if (resolvedKind == TableCellImageKind.SCREENSHOT) {
            TableScreenshotShape
        } else {
            TableBadgeShape
        }
    key(retryKey) {
        Box(
            modifier =
                Modifier
                    .clip(clipShape)
                    .then(imageClickModifier),
        ) {
            AsyncImage(
                model = request,
                contentDescription = image.alt.ifBlank { null },
                contentScale = contentScale,
                onLoading = {
                    isLoading = true
                    loadFailed = false
                },
                onSuccess = { state ->
                    isLoading = false
                    loadFailed = false
                    val intrinsic = state.painter.intrinsicSize
                    if (intrinsic != Size.Unspecified &&
                        intrinsic.width.isFinite() &&
                        intrinsic.height.isFinite() &&
                        intrinsic.width > 0f &&
                        intrinsic.height > 0f
                    ) {
                        val aspect = sanitizeImageAspectRatio(intrinsic.width, intrinsic.height)
                        if (aspect != null && cachedAspectRatio != aspect) {
                            cachedAspectRatio = aspect
                        }
                        if (isSvg && hint == null) {
                            val wDp = intrinsic.width / density.density
                            val hDp = intrinsic.height / density.density
                            val rawAspect = wDp / hDp
                            when {
                                hDp <= 48f && rawAspect >= 1.5f && wDp <= 420f -> {
                                    val badgeH = hDp.coerceIn(20f, 32f)
                                    putCachedImageLayoutMeta(
                                        image.url,
                                        CachedImageLayoutMeta(
                                            isBadge = true,
                                            badgeHeightDp = badgeH,
                                            aspectRatio = aspect,
                                        ),
                                    )
                                    if (resolvedKind != TableCellImageKind.BADGE) {
                                        resolvedKind = TableCellImageKind.BADGE
                                    }
                                    if (detectedBadgeHeightDp?.value != badgeH) {
                                        detectedBadgeHeightDp = badgeH.dp
                                    }
                                }
                                resolvedKind == TableCellImageKind.SCREENSHOT &&
                                    wDp <= 48f &&
                                    hDp <= 48f -> {
                                    putCachedImageLayoutMeta(
                                        image.url,
                                        CachedImageLayoutMeta(isIcon = true, aspectRatio = aspect),
                                    )
                                    resolvedKind = TableCellImageKind.ICON
                                }
                                aspect != null -> recordCachedImageAspectRatio(image.url, aspect)
                            }
                        } else if (aspect != null) {
                            recordCachedImageAspectRatio(image.url, aspect)
                        }
                    }
                },
                onError = { error ->
                    isLoading = false
                    loadFailed = true
                    if (isDebuggable(context)) {
                        Log.w(
                            "LitHubMarkdown",
                            "Table cell image failed to load (${error.result.throwable.javaClass.simpleName})",
                        )
                    }
                },
                modifier = sizeModifier,
            )
            if (isLoading) {
                LitHubShimmerBox(
                    modifier =
                        if (hasExactImageBounds) {
                            Modifier.matchParentSize()
                        } else {
                            loadingFallbackModifier
                        },
                    shape = clipShape,
                )
            }
        }
    }
}

private val SAFE_GITHUB_USERNAME_REGEX = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?$")
private val EXPLICIT_SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

private fun isDebuggable(context: Context): Boolean =
    (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

internal fun isAllowedMarkdownUri(uri: String): Boolean {
    val trimmed = uri.trim()
    if (trimmed.isEmpty()) return false
    return (trimmed.startsWith("#") && trimmed.length > 1) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("mailto:", ignoreCase = true) ||
        trimmed.startsWith(USER_MENTION_SCHEME, ignoreCase = true)
}

internal fun resolveAnchorFallbackUrl(
    fragment: String,
    baseWebUrl: String?,
): String? {
    val trimmedFragment = fragment.trim()
    if (!trimmedFragment.startsWith("#") || trimmedFragment.length <= 1) return null
    val normalizedBase = baseWebUrl?.trim()?.substringBefore('#')?.takeIf { it.isNotEmpty() } ?: return null
    if (!isAllowedRemoteImageUrl(normalizedBase)) return null
    return "$normalizedBase$trimmedFragment"
}

internal fun isAllowedRemoteImageUrl(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true)
}

private const val MAX_MARKDOWN_IMAGE_HEIGHT_DP = 420f
private const val MIN_BADGE_HEIGHT_DP = 20f
private const val MAX_BADGE_HEIGHT_DP = 44f
private const val MAX_BADGE_WIDTH_DP = 420f
private const val MAX_INLINE_ICON_DP = 40f
private const val MIN_INLINE_ICON_DP = 18f
private const val MIN_LOGO_WIDTH_DP = 120f

internal fun computeCachedMarkdownImagePlaceholderSize(
    density: Density,
    containerSize: Size,
    cachedAspectRatio: Float,
    isLikelyBadge: Boolean = false,
    sizeHint: MarkdownImageSizeHint? = null,
): Size? {
    val aspect = clampImageAspectRatio(cachedAspectRatio)
    val hasContainerWidth =
        containerSize != Size.Unspecified && containerSize.width.isFinite() && containerSize.width > 0f
    return if (aspect == null || !hasContainerWidth) {
        null
    } else {
        val containerWDp = containerSize.width / density.density
        when {
            sizeHint?.widthDp != null && sizeHint.heightDp != null -> null
            sizeHint?.heightDp != null -> {
                var targetHDp = sizeHint.heightDp.toFloat()
                var targetWDp = targetHDp * aspect
                if (targetWDp > containerWDp) {
                    val scale = containerWDp / targetWDp
                    targetWDp = containerWDp
                    targetHDp *= scale
                }
                Size(targetWDp.coerceAtLeast(1f), targetHDp.coerceAtLeast(1f))
            }
            sizeHint?.widthDp != null -> {
                val targetWDp = minOf(sizeHint.widthDp.toFloat(), containerWDp)
                Size(targetWDp.coerceAtLeast(1f), (targetWDp / aspect).coerceAtLeast(1f))
            }
            isLikelyBadge -> {
                val badgeHDp = MIN_BADGE_HEIGHT_DP
                val badgeWDp = minOf(containerWDp, (badgeHDp * aspect).coerceAtLeast(badgeHDp))
                Size(badgeWDp, badgeHDp)
            }
            else -> {
                var targetWDp = containerWDp
                var targetHDp = targetWDp / aspect
                if (targetHDp > MAX_MARKDOWN_IMAGE_HEIGHT_DP) {
                    targetHDp = MAX_MARKDOWN_IMAGE_HEIGHT_DP
                    targetWDp = minOf(containerWDp, targetHDp * aspect)
                }
                Size(targetWDp.coerceAtLeast(1f), targetHDp.coerceAtLeast(1f))
            }
        }
    }
}

internal fun computeMarkdownImagePlaceholderSize(
    density: Density,
    containerSize: Size,
    intrinsicImageSize: Size,
    isLikelyBadge: Boolean = false,
    sizeHint: MarkdownImageSizeHint? = null,
): Size {
    if (containerSize == Size.Unspecified || containerSize.width <= 0f || !containerSize.width.isFinite()) {
        if (sizeHint?.widthDp != null && sizeHint.heightDp != null) {
            return Size(sizeHint.widthDp.toFloat(), sizeHint.heightDp.toFloat())
        }
        return if (isLikelyBadge) Size(96f, 22f) else Size(180f, 180f)
    }
    val containerWDp = containerSize.width / density.density
    val hasValidIntrinsic =
        intrinsicImageSize != Size.Unspecified &&
            intrinsicImageSize.width > 0f &&
            intrinsicImageSize.height > 0f &&
            intrinsicImageSize.width.isFinite() &&
            intrinsicImageSize.height.isFinite()
    val aspectFromIntrinsic =
        if (hasValidIntrinsic) {
            (intrinsicImageSize.width / intrinsicImageSize.height).coerceIn(0.1f, 20f)
        } else {
            null
        }

    if (sizeHint != null) {
        val hintW = sizeHint.widthDp?.toFloat()
        val hintH = sizeHint.heightDp?.toFloat()
        var targetWDp: Float
        var targetHDp: Float
        when {
            hintW != null && hintH != null -> {
                targetWDp = hintW
                targetHDp = hintH
                if (targetWDp > containerWDp) {
                    val scale = containerWDp / targetWDp
                    targetWDp = containerWDp
                    targetHDp *= scale
                }
            }
            hintH != null -> {
                targetHDp = hintH
                targetWDp = targetHDp * (aspectFromIntrinsic ?: 1f)
                if (targetWDp > containerWDp) {
                    val scale = containerWDp / targetWDp
                    targetWDp = containerWDp
                    targetHDp *= scale
                }
            }
            hintW != null -> {
                targetWDp = minOf(hintW, containerWDp)
                targetHDp = targetWDp / (aspectFromIntrinsic ?: 1f)
            }
            else -> {
                targetWDp = minOf(containerWDp, 180f)
                targetHDp = targetWDp / (aspectFromIntrinsic ?: 1f)
            }
        }
        return Size(targetWDp.coerceAtLeast(1f), targetHDp.coerceAtLeast(1f))
    }

    if (!hasValidIntrinsic) {
        if (isLikelyBadge) {
            return Size(minOf(containerWDp, 96f), 22f)
        }
        val loadingWDp = minOf(containerWDp, 240f)
        val loadingHDp = 96f
        return Size(loadingWDp, loadingHDp)
    }

    val wDp = intrinsicImageSize.width / density.density
    val hDp = intrinsicImageSize.height / density.density
    val aspectRatio = aspectFromIntrinsic ?: 1f

    val isBadge = hDp <= MAX_BADGE_HEIGHT_DP && aspectRatio >= 1.5f && wDp <= MAX_BADGE_WIDTH_DP
    val isInlineIcon = maxOf(wDp, hDp) <= MAX_INLINE_ICON_DP && aspectRatio in 0.6f..1.5f

    var targetWDp: Float
    var targetHDp: Float
    when {
        isBadge -> {
            targetHDp = maxOf(hDp, MIN_BADGE_HEIGHT_DP)
            targetWDp = targetHDp * aspectRatio
            if (targetWDp > containerWDp) {
                targetWDp = containerWDp
                targetHDp = targetWDp / aspectRatio
            }
        }
        isInlineIcon -> {
            val base = maxOf(wDp, hDp, MIN_INLINE_ICON_DP)
            targetWDp = minOf(base, containerWDp)
            targetHDp = targetWDp / aspectRatio
        }
        else -> {
            // Diagrams, charts, banners, screenshots, and larger logos: scale cleanly to fill
            // available width (or a readable minimum width for compact square/portrait logos)
            // while preserving exact aspect ratio and capping vertical height.
            targetWDp =
                if (aspectRatio >= 1.3f || wDp >= MIN_LOGO_WIDTH_DP) {
                    containerWDp
                } else {
                    minOf(containerWDp, maxOf(wDp, MIN_LOGO_WIDTH_DP))
                }
            targetHDp = targetWDp / aspectRatio
            if (targetHDp > MAX_MARKDOWN_IMAGE_HEIGHT_DP) {
                targetHDp = MAX_MARKDOWN_IMAGE_HEIGHT_DP
                targetWDp = minOf(containerWDp, targetHDp * aspectRatio)
            }
        }
    }

    return Size(targetWDp, targetHDp)
}

internal data class MarkdownBlockImageSpec(
    val imageUrl: String,
    val alt: String,
    val linkUrl: String? = null,
    val sizeHint: MarkdownImageSizeHint? = null,
)

private val BlockImageShape = RoundedCornerShape(0.dp)

private fun isLikelyBadgeUrl(url: String): Boolean {
    val lower = url.lowercase()
    val path = lower.substringBefore('#').substringBefore('?')
    return lower.contains("img.shields.io/") ||
        lower.contains("badgen.net/") ||
        lower.contains("codecov.io/") ||
        lower.contains("coveralls.io/") ||
        lower.contains("badge.svg") ||
        lower.contains("badge.png") ||
        path.endsWith("/badge")
}

private fun extractImageSpecFromNode(
    content: String,
    imageNode: ASTNode,
): MarkdownBlockImageSpec? {
    val linkNode =
        imageNode.children.firstOrNull { it.type == MarkdownElementTypes.INLINE_LINK }
            ?: return null
    val rawDest =
        linkNode.children
            .firstOrNull { it.type == MarkdownElementTypes.LINK_DESTINATION }
            ?.getTextInNode(content)
            ?.toString()
            ?.trim()
            ?.removePrefix("<")
            ?.removeSuffix(">")
            ?: return null
    val (dest, sizeHint) = extractImageSizeHint(rawDest)
    if (!isAllowedRemoteImageUrl(dest)) return null
    val alt =
        linkNode.children
            .firstOrNull { it.type == MarkdownElementTypes.LINK_TEXT }
            ?.getTextInNode(content)
            ?.toString()
            ?.trim()
            ?.removePrefix("[")
            ?.removeSuffix("]")
            ?.trim()
            .orEmpty()
    return MarkdownBlockImageSpec(imageUrl = dest, alt = alt, sizeHint = sizeHint)
}

private fun extractStandaloneBlockImages(
    content: String,
    paragraphNode: ASTNode,
): List<MarkdownBlockImageSpec>? {
    if (paragraphNode.type != MarkdownElementTypes.PARAGRAPH) return null
    val images = mutableListOf<MarkdownBlockImageSpec>()
    for (child in paragraphNode.children) {
        when (child.type) {
            MarkdownTokenTypes.WHITE_SPACE,
            MarkdownTokenTypes.EOL,
            MarkdownTokenTypes.HARD_LINE_BREAK,
            -> continue

            MarkdownElementTypes.IMAGE -> {
                val spec = extractImageSpecFromNode(content, child) ?: return null
                images += spec
            }

            MarkdownElementTypes.INLINE_LINK -> {
                val linkTextNode =
                    child.children.firstOrNull { it.type == MarkdownElementTypes.LINK_TEXT }
                        ?: return null
                var nestedImage: MarkdownBlockImageSpec? = null
                for (textChild in linkTextNode.children) {
                    when (textChild.type) {
                        MarkdownTokenTypes.LBRACKET,
                        MarkdownTokenTypes.RBRACKET,
                        MarkdownTokenTypes.WHITE_SPACE,
                        MarkdownTokenTypes.EOL,
                        -> continue

                        MarkdownElementTypes.IMAGE -> {
                            if (nestedImage != null) return null
                            nestedImage = extractImageSpecFromNode(content, textChild) ?: return null
                        }

                        else -> return null
                    }
                }
                val spec = nestedImage ?: return null
                val linkUrl =
                    child.children
                        .firstOrNull { it.type == MarkdownElementTypes.LINK_DESTINATION }
                        ?.getTextInNode(content)
                        ?.toString()
                        ?.trim()
                        ?.removePrefix("<")
                        ?.removeSuffix(">")
                        ?.takeIf { isAllowedMarkdownUri(it) }
                images += spec.copy(linkUrl = linkUrl)
            }

            else -> {
                val raw = child.getTextInNode(content).toString()
                if (raw.isNotBlank()) return null
            }
        }
    }
    if (images.isEmpty()) return null
    return images
}

@Composable
private fun MarkdownBlockImages(images: List<MarkdownBlockImageSpec>) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isDark = LitHubTheme.extendedColors.isDark
    val svgAdaptationMode = LocalSvgAdaptationMode.current
    val imagePreviewer = LocalImagePreviewer.current
    val uriHandler = LocalUriHandler.current

    if (images.size == 1) {
        val spec = images[0]
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            MarkdownBlockImageItem(
                spec = spec,
                isBadge = isLikelyBadgeUrl(spec.imageUrl) || spec.sizeHint?.isCompactBadge == true,
                context = context,
                density = density,
                isDark = isDark,
                svgAdaptationMode = svgAdaptationMode,
                imagePreviewer = imagePreviewer,
                uriHandler = uriHandler,
            )
        }
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            images.forEach { spec ->
                MarkdownBlockImageItem(
                    spec = spec,
                    isBadge = isLikelyBadgeUrl(spec.imageUrl) || spec.sizeHint?.isCompactBadge == true,
                    context = context,
                    density = density,
                    isDark = isDark,
                    svgAdaptationMode = svgAdaptationMode,
                    imagePreviewer = imagePreviewer,
                    uriHandler = uriHandler,
                )
            }
        }
    }
}

@Composable
internal fun MarkdownImageErrorCard(
    alt: String,
    compact: Boolean,
    onRetry: (() -> Unit)?,
    onLinkClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    labelStyle: TextStyle = MaterialTheme.typography.bodySmall,
) {
    val extended = LitHubTheme.extendedColors
    val label =
        alt.trim().ifBlank {
            stringResource(com.lithub.android.core.designsystem.R.string.designsystem_image_load_failed)
        }
    val clickModifier =
        if (onLinkClick != null) {
            Modifier.clickable(onClick = onLinkClick)
        } else {
            Modifier
        }
    Box(
        modifier =
            modifier
                .heightIn(min = if (compact) IMAGE_ERROR_CARD_MIN_TOUCH_SIZE else IMAGE_ERROR_CARD_BLOCK_MIN_HEIGHT)
                .background(color = extended.surfaceInset, shape = LitHubControlShape)
                .border(width = IMAGE_ERROR_BORDER_WIDTH, color = extended.cardBorder, shape = LitHubControlShape)
                .then(clickModifier)
                .padding(if (compact) IMAGE_ERROR_COMPACT_PADDING else IMAGE_ERROR_CARD_PADDING),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = IMAGE_ERROR_ICON_ALPHA),
                modifier = Modifier.size(if (compact) IMAGE_ERROR_COMPACT_ICON_SIZE else IMAGE_ERROR_ICON_SIZE),
            )
            Text(
                text = label,
                style = labelStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = if (compact) 2 else 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (onRetry != null) {
                FilledTonalButton(
                    onClick = onRetry,
                    shape = LitHubControlShape,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(IMAGE_ERROR_RETRY_ICON_SIZE),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(com.lithub.android.core.designsystem.R.string.designsystem_image_retry),
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownBlockImageItem(
    spec: MarkdownBlockImageSpec,
    isBadge: Boolean,
    context: Context,
    density: Density,
    isDark: Boolean,
    svgAdaptationMode: SvgAdaptationMode,
    imagePreviewer: ((MediaPreviewRequest) -> Unit)?,
    uriHandler: UriHandler,
) {
    val cachedMeta = remember(spec.imageUrl) { getCachedImageLayoutMeta(spec.imageUrl) }
    var retryKey by remember(spec.imageUrl) { mutableIntStateOf(0) }
    var loadFailed by remember(spec.imageUrl) { mutableStateOf(false) }
    var isLoading by remember(spec.imageUrl, retryKey) { mutableStateOf(true) }
    var cachedAspectRatio by remember(spec.imageUrl) { mutableStateOf(cachedMeta?.aspectRatio) }
    var smallRasterMaxWidthDp by remember(spec.imageUrl) {
        mutableStateOf(cachedMeta?.smallWidthDp?.dp)
    }
    var detectedBadgeHeightDp by remember(spec.imageUrl) {
        mutableStateOf(cachedMeta?.badgeHeightDp?.dp)
    }
    val effectiveIsBadge = isBadge || detectedBadgeHeightDp != null
    val isLargeBadge = remember(spec.imageUrl) { isLargeShieldsBadgeUrl(spec.imageUrl) }
    val safeLinkUrl =
        remember(spec.linkUrl) {
            spec.linkUrl?.takeIf { isAllowedMarkdownUri(it) }
        }

    val clickModifier =
        when {
            effectiveIsBadge && safeLinkUrl != null -> Modifier.clickable { uriHandler.openUri(safeLinkUrl) }
            spec.sizeHint?.isCompactIcon == true && safeLinkUrl != null ->
                Modifier.clickable {
                    uriHandler.openUri(safeLinkUrl)
                }
            imagePreviewer != null ->
                Modifier.clickable(
                    interactionSource = remember(spec.imageUrl) { MutableInteractionSource() },
                    indication = null,
                ) {
                    imagePreviewer(
                        MediaPreviewRequest(
                            imageUrl = spec.imageUrl,
                            title = spec.alt.ifBlank { extractMediaTitleFromUrl(spec.imageUrl) },
                            sourceUrl = safeLinkUrl,
                        ),
                    )
                }
            safeLinkUrl != null -> Modifier.clickable { uriHandler.openUri(safeLinkUrl) }
            else -> Modifier
        }

    if (loadFailed) {
        val isCompactError = effectiveIsBadge || spec.sizeHint?.isCompactIcon == true
        MarkdownImageErrorCard(
            alt = spec.alt,
            compact = isCompactError,
            onRetry = {
                loadFailed = false
                isLoading = true
                retryKey++
            },
            onLinkClick = safeLinkUrl?.let { url -> { uriHandler.openUri(url) } },
            modifier =
                if (isCompactError) {
                    Modifier.widthIn(min = IMAGE_ERROR_CARD_MIN_TOUCH_SIZE)
                } else {
                    Modifier.fillMaxWidth()
                },
        )
        return
    }

    val isSvg = remember(spec.imageUrl) { isLikelySvgUrl(spec.imageUrl) }
    val request =
        remember(spec.imageUrl, retryKey, isSvg, context, isDark, svgAdaptationMode) {
            ImageRequest
                .Builder(context)
                .data(spec.imageUrl)
                .apply {
                    if (isSvg) {
                        size(CoilSize.ORIGINAL)
                    } else {
                        size(MARKDOWN_RASTER_MAX_SIZE)
                        precision(Precision.INEXACT)
                    }
                }.svgDarkModeAdaptation(isDarkTheme = isDark, mode = svgAdaptationMode)
                .build()
        }

    val hint = spec.sizeHint
    val badgeHeightDp =
        detectedBadgeHeightDp
            ?: hint?.heightDp?.dp?.coerceIn(18.dp, 40.dp)
            ?: if (isLargeBadge) TABLE_LARGE_BADGE_HEIGHT else TABLE_BADGE_HEIGHT
    val aspectForLayout = cachedAspectRatio
    val clipShape =
        when {
            hint?.widthDp != null && hint.heightDp != null ->
                if (hint.isCompactBadge || hint.isCompactIcon) TableBadgeShape else BlockImageShape
            hint?.heightDp != null ->
                if (hint.heightDp <= MAX_BADGE_HEIGHT_DP.toInt()) TableBadgeShape else BlockImageShape
            effectiveIsBadge -> TableBadgeShape
            else -> BlockImageShape
        }
    val hasExactImageBounds =
        when {
            hint?.widthDp != null && hint.heightDp != null -> true
            hint?.heightDp != null -> aspectForLayout != null
            hint?.widthDp != null -> aspectForLayout != null
            effectiveIsBadge -> false
            else -> aspectForLayout != null
        }
    val sizingModifier =
        when {
            hint?.widthDp != null && hint.heightDp != null -> {
                val maxH = hint.heightDp.dp.coerceAtMost(MAX_MARKDOWN_IMAGE_HEIGHT_DP.dp)
                if (hint.isCompactBadge || hint.isCompactIcon) {
                    Modifier.size(width = hint.widthDp.dp, height = maxH)
                } else {
                    val hintAspect = sanitizeImageAspectRatio(hint.widthDp.toFloat(), hint.heightDp.toFloat())
                    val base = Modifier.widthIn(max = hint.widthDp.dp).heightIn(max = maxH)
                    if (hintAspect != null) base.aspectRatio(hintAspect) else base.height(maxH)
                }
            }

            hint?.heightDp != null -> {
                val maxH = hint.heightDp.dp.coerceAtMost(MAX_MARKDOWN_IMAGE_HEIGHT_DP.dp)
                if (aspectForLayout != null && hint.heightDp > MAX_BADGE_HEIGHT_DP.toInt()) {
                    Modifier.heightIn(max = maxH).aspectRatio(aspectForLayout)
                } else {
                    Modifier.height(maxH)
                }
            }

            hint?.widthDp != null -> {
                val base =
                    Modifier
                        .widthIn(max = hint.widthDp.dp)
                        .heightIn(max = MAX_MARKDOWN_IMAGE_HEIGHT_DP.dp)
                if (aspectForLayout != null) base.aspectRatio(aspectForLayout) else base
            }

            effectiveIsBadge ->
                Modifier
                    .height(badgeHeightDp)
                    .widthIn(min = badgeHeightDp, max = BLOCK_BADGE_MAX_WIDTH_DP.dp)

            else -> {
                val cappedWidth = smallRasterMaxWidthDp
                if (aspectForLayout != null) {
                    val widthBase =
                        if (cappedWidth != null) {
                            Modifier.widthIn(max = cappedWidth)
                        } else {
                            Modifier
                        }
                    widthBase
                        .heightIn(max = MAX_MARKDOWN_IMAGE_HEIGHT_DP.dp)
                        .aspectRatio(aspectForLayout)
                } else {
                    val widthModifier =
                        if (cappedWidth != null) {
                            Modifier.widthIn(max = cappedWidth)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    widthModifier.heightIn(max = MAX_MARKDOWN_IMAGE_HEIGHT_DP.dp)
                }
            }
        }
    val loadingFallbackModifier =
        when {
            hint?.heightDp != null -> {
                val maxH = hint.heightDp.dp.coerceAtMost(MAX_MARKDOWN_IMAGE_HEIGHT_DP.dp)
                if (hint.isCompactBadge) {
                    Modifier.width(DEFAULT_BADGE_LOADING_WIDTH).height(maxH)
                } else if (hint.isCompactIcon || hint.heightDp <= MAX_BADGE_HEIGHT_DP.toInt()) {
                    Modifier.size(maxH)
                } else {
                    Modifier.fillMaxWidth().height(maxH)
                }
            }

            hint?.widthDp != null -> {
                val maxW = hint.widthDp.dp
                if (hint.isCompactIcon) {
                    Modifier.size(maxW)
                } else {
                    Modifier
                        .widthIn(max = maxW)
                        .fillMaxWidth()
                        .height(DEFAULT_BLOCK_IMAGE_LOADING_HEIGHT)
                }
            }

            effectiveIsBadge -> {
                val badgeW =
                    aspectForLayout
                        ?.let { (badgeHeightDp.value * it).coerceIn(badgeHeightDp.value, BLOCK_BADGE_MAX_WIDTH_DP).dp }
                        ?: DEFAULT_BADGE_LOADING_WIDTH
                Modifier.width(badgeW).height(badgeHeightDp)
            }

            else -> {
                val cappedWidth = smallRasterMaxWidthDp
                if (cappedWidth != null) {
                    Modifier
                        .widthIn(max = cappedWidth)
                        .fillMaxWidth()
                        .height(DEFAULT_BLOCK_IMAGE_LOADING_HEIGHT)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height(DEFAULT_BLOCK_IMAGE_LOADING_HEIGHT)
                }
            }
        }

    key(retryKey) {
        Box(
            modifier =
                Modifier
                    .clip(clipShape)
                    .then(clickModifier),
        ) {
            AsyncImage(
                model = request,
                contentDescription = spec.alt.ifBlank { null },
                contentScale = ContentScale.Fit,
                onLoading = {
                    isLoading = true
                    loadFailed = false
                },
                onSuccess = { state ->
                    isLoading = false
                    loadFailed = false
                    val intrinsic = state.painter.intrinsicSize
                    if (intrinsic != Size.Unspecified &&
                        intrinsic.width.isFinite() &&
                        intrinsic.height.isFinite() &&
                        intrinsic.width > 0f &&
                        intrinsic.height > 0f
                    ) {
                        val aspect = sanitizeImageAspectRatio(intrinsic.width, intrinsic.height)
                        if (aspect != null && cachedAspectRatio != aspect) {
                            cachedAspectRatio = aspect
                        }
                        val wDp = intrinsic.width / density.density
                        val hDp = intrinsic.height / density.density
                        if (isSvg && hint == null && !isBadge) {
                            val rawAspect = wDp / hDp
                            when {
                                hDp <= 48f && rawAspect >= 1.5f && wDp <= 420f -> {
                                    val badgeH = hDp.coerceIn(20f, 34f)
                                    putCachedImageLayoutMeta(
                                        spec.imageUrl,
                                        CachedImageLayoutMeta(
                                            isBadge = true,
                                            badgeHeightDp = badgeH,
                                            aspectRatio = aspect,
                                        ),
                                    )
                                    if (detectedBadgeHeightDp?.value != badgeH) {
                                        detectedBadgeHeightDp = badgeH.dp
                                    }
                                }
                                wDp <= 320f && hDp <= 120f -> {
                                    putCachedImageLayoutMeta(
                                        spec.imageUrl,
                                        CachedImageLayoutMeta(smallWidthDp = wDp, aspectRatio = aspect),
                                    )
                                    if (smallRasterMaxWidthDp?.value != wDp) {
                                        smallRasterMaxWidthDp = wDp.dp
                                    }
                                }
                                aspect != null -> recordCachedImageAspectRatio(spec.imageUrl, aspect)
                            }
                        } else if (!isBadge &&
                            !isSvg &&
                            hint == null &&
                            intrinsic.width in 1f..320f &&
                            intrinsic.height in 1f..320f
                        ) {
                            val targetW = maxOf(wDp, MIN_LOGO_WIDTH_DP)
                            putCachedImageLayoutMeta(
                                spec.imageUrl,
                                CachedImageLayoutMeta(smallWidthDp = targetW, aspectRatio = aspect),
                            )
                            if (smallRasterMaxWidthDp?.value != targetW) {
                                smallRasterMaxWidthDp = targetW.dp
                            }
                        } else if (aspect != null) {
                            recordCachedImageAspectRatio(spec.imageUrl, aspect)
                        }
                    }
                },
                onError = {
                    isLoading = false
                    loadFailed = true
                },
                modifier = sizingModifier,
            )
            if (isLoading) {
                LitHubShimmerBox(
                    modifier =
                        if (hasExactImageBounds) {
                            Modifier.matchParentSize()
                        } else {
                            loadingFallbackModifier
                        },
                    shape = clipShape,
                )
            }
        }
    }
}

private val MARKDOWN_RASTER_MAX_SIZE = CoilSize(1024, 1024)

private fun isLikelySvgUrl(url: String): Boolean {
    val lower = url.lowercase()
    val path = lower.substringBefore('#').substringBefore('?')
    return path.endsWith(".svg") ||
        path.endsWith(".svgz") ||
        lower.contains("img.shields.io/") ||
        lower.contains("badgen.net/") ||
        lower.contains("format=svg")
}

private class TonalPlaceholderPainter(
    private val fillColor: Color,
) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        drawRect(color = fillColor)
    }
}

private class InlineImageErrorPainter(
    private val fillColor: Color,
    private val borderColor: Color,
    private val iconPainter: Painter,
    private val iconTint: Color,
) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        drawRect(color = fillColor)
        val strokePx = IMAGE_ERROR_BORDER_WIDTH.toPx()
        drawRect(
            color = borderColor,
            style = Stroke(width = strokePx),
        )
        val iconPx =
            minOf(
                INLINE_ERROR_MAX_ICON_SIZE.toPx(),
                minOf(size.width, size.height) * INLINE_ERROR_ICON_SCALE,
            )
        if (iconPx > 0f) {
            val left = (size.width - iconPx) / 2f
            val top = (size.height - iconPx) / 2f
            translate(left = left, top = top) {
                with(iconPainter) {
                    draw(
                        size = Size(iconPx, iconPx),
                        colorFilter = ColorFilter.tint(iconTint),
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberInlineImagePainters(): Pair<Painter, Painter> {
    val extended = LitHubTheme.extendedColors
    val shimmerBase = extended.shimmerBase
    val surfaceInset = extended.surfaceInset
    val cardBorder = extended.cardBorder
    val errorIconTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = IMAGE_ERROR_ICON_ALPHA)
    val errorVectorPainter = rememberVectorPainter(LitHubIcons.ErrorOutline)
    val placeholderPainter = remember(shimmerBase) { TonalPlaceholderPainter(fillColor = shimmerBase) }
    val errorPainter =
        remember(surfaceInset, cardBorder, errorVectorPainter, errorIconTint) {
            InlineImageErrorPainter(
                fillColor = surfaceInset,
                borderColor = cardBorder,
                iconPainter = errorVectorPainter,
                iconTint = errorIconTint,
            )
        }
    return placeholderPainter to errorPainter
}

internal object SafeCoil3ImageTransformer : ImageTransformer {
    @Composable
    override fun transform(link: String): ImageData? {
        val (cleanLink, _) = remember(link) { extractImageSizeHint(link) }
        if (!isAllowedRemoteImageUrl(cleanLink)) return null
        val context = LocalContext.current
        val isDark = LitHubTheme.extendedColors.isDark
        val svgAdaptationMode = LocalSvgAdaptationMode.current
        val imagePreviewer = LocalImagePreviewer.current
        val isSvg = remember(cleanLink) { isLikelySvgUrl(cleanLink) }
        val (placeholderPainter, errorPainter) = rememberInlineImagePainters()
        val request =
            remember(cleanLink, isSvg, context, isDark, svgAdaptationMode) {
                ImageRequest
                    .Builder(context)
                    .data(cleanLink)
                    .apply {
                        if (isSvg) {
                            size(CoilSize.ORIGINAL)
                        } else {
                            size(MARKDOWN_RASTER_MAX_SIZE)
                            precision(Precision.INEXACT)
                        }
                    }.svgDarkModeAdaptation(isDarkTheme = isDark, mode = svgAdaptationMode)
                    .build()
            }
        val imageModifier =
            if (imagePreviewer != null) {
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember(cleanLink) { MutableInteractionSource() },
                        indication = null,
                    ) {
                        imagePreviewer(
                            MediaPreviewRequest(
                                imageUrl = cleanLink,
                                title = extractMediaTitleFromUrl(cleanLink),
                            ),
                        )
                    }
            } else {
                Modifier.fillMaxSize()
            }
        return ImageData(
            painter =
                rememberAsyncImagePainter(
                    model = request,
                    placeholder = placeholderPainter,
                    error = errorPainter,
                    onSuccess = { state ->
                        val intrinsic = state.painter.intrinsicSize
                        sanitizeImageAspectRatio(intrinsic.width, intrinsic.height)?.let { ratio ->
                            recordCachedImageAspectRatio(cleanLink, ratio)
                        }
                    },
                ),
            modifier = imageModifier,
            contentScale = ContentScale.Fit,
        )
    }

    @Composable
    override fun intrinsicSize(painter: Painter): Size = Coil3ImageTransformerImpl.intrinsicSize(painter)

    override fun placeholderConfig(
        link: String,
        density: Density,
        containerSize: Size,
        imageWidth: ImageWidth,
        imageSize: Size,
        imageSizeChanged: ((String, Size) -> Unit)?,
    ): PlaceholderConfig {
        val (cleanLink, sizeHint) = extractImageSizeHint(link)
        val cachedMeta = getCachedImageLayoutMeta(cleanLink)
        val isLikelyBadge =
            isLikelyBadgeUrl(cleanLink) ||
                sizeHint?.isCompactBadge == true ||
                cachedMeta?.isBadge == true
        val hasIntrinsic = sanitizeImageAspectRatio(imageSize.width, imageSize.height) != null
        val cachedSize =
            if (!hasIntrinsic && cachedMeta?.aspectRatio != null) {
                computeCachedMarkdownImagePlaceholderSize(
                    density = density,
                    containerSize = containerSize,
                    cachedAspectRatio = cachedMeta.aspectRatio,
                    isLikelyBadge = isLikelyBadge,
                    sizeHint = sizeHint,
                )
            } else {
                null
            }
        return PlaceholderConfig(
            size =
                cachedSize
                    ?: computeMarkdownImagePlaceholderSize(
                        density = density,
                        containerSize = containerSize,
                        intrinsicImageSize = imageSize,
                        isLikelyBadge = isLikelyBadge,
                        sizeHint = sizeHint,
                    ),
        )
    }
}

@Suppress("LongParameterList")
internal fun createMarkdownUriHandler(
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
    fallbackUriHandler: UriHandler,
    onImagePreview: ((MediaPreviewRequest) -> Unit)? = null,
    onAnchorClick: ((String) -> Boolean)? = null,
    onAnchorFallbackClick: ((String) -> Unit)? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): UriHandler =
    object : UriHandler {
        override fun openUri(uri: String) {
            val trimmed = uri.trim()
            if (trimmed.startsWith("#")) {
                val slug = trimmed.removePrefix("#").trim()
                if (slug.isEmpty()) return
                if (onAnchorClick?.invoke(slug) == true) return
                val anchorBaseUrl = pageWebUrl?.takeIf { it.isNotBlank() } ?: baseWebUrl
                val fallbackUrl = resolveAnchorFallbackUrl(trimmed, anchorBaseUrl) ?: return
                if (onAnchorFallbackClick != null) {
                    onAnchorFallbackClick(fallbackUrl)
                } else {
                    runCatching { fallbackUriHandler.openUri(fallbackUrl) }.getOrElse { }
                }
            } else if (trimmed.startsWith(USER_MENTION_SCHEME, ignoreCase = true)) {
                val username = trimmed.substring(USER_MENTION_SCHEME.length)
                if (!SAFE_GITHUB_USERNAME_REGEX.matches(username)) return
                if (onUserClick != null) {
                    onUserClick(username)
                } else {
                    val profileUrl =
                        com.lithub.android.core.model.GitHubUrlBuilder
                            .userUrl(username, webBaseUrl)
                    onLinkClick?.invoke(profileUrl)
                        ?: runCatching { fallbackUriHandler.openUri(profileUrl) }.getOrElse { }
                }
            } else if (isAllowedMarkdownUri(trimmed)) {
                if (onImagePreview != null) {
                    val blobRawImageUrl = resolveGitHubBlobToRawImageUrl(trimmed, webBaseUrl = webBaseUrl)
                    if (blobRawImageUrl != null) {
                        onImagePreview(
                            MediaPreviewRequest(
                                imageUrl = blobRawImageUrl,
                                title = extractMediaTitleFromUrl(blobRawImageUrl),
                                sourceUrl = trimmed,
                            ),
                        )
                        return
                    }
                    if (isLikelyImageUrl(trimmed)) {
                        onImagePreview(
                            MediaPreviewRequest(
                                imageUrl = trimmed,
                                title = extractMediaTitleFromUrl(trimmed),
                                sourceUrl = trimmed,
                            ),
                        )
                        return
                    }
                }
                onLinkClick?.invoke(trimmed) ?: runCatching { fallbackUriHandler.openUri(trimmed) }.getOrElse { }
            }
        }
    }

private val SUMMARY_INLINE_TOKEN_REGEX =
    Regex(
        """\[([^\]]+)]\(([^)\s]+)\)|\*\*([^*]+)\*\*|__([^_]+)__|`([^`]+)`|~~([^~]+)~~|(?<!\w)\*([^*\n]+)\*(?!\w)""",
    )

internal fun buildSummaryAnnotatedString(
    summaryMarkdown: String,
    linkColor: Color,
    codeBackground: Color,
): AnnotatedString =
    buildAnnotatedString {
        appendSummaryInline(
            text = summaryMarkdown,
            linkColor = linkColor,
            codeBackground = codeBackground,
            depth = 0,
        )
    }

private fun AnnotatedString.Builder.appendSummaryInline(
    text: String,
    linkColor: Color,
    codeBackground: Color,
    depth: Int,
) {
    if (depth > 2) {
        append(text)
        return
    }
    var cursor = 0
    for (match in SUMMARY_INLINE_TOKEN_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        when {
            match.groupValues[1].isNotEmpty() -> {
                val label = match.groupValues[1]
                val url = match.groupValues[2]
                withLink(
                    LinkAnnotation.Url(
                        url = url,
                        styles =
                            TextLinkStyles(
                                style =
                                    SpanStyle(
                                        color = linkColor,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = TextDecoration.Underline,
                                    ),
                            ),
                    ),
                ) {
                    appendSummaryInline(
                        text = label,
                        linkColor = linkColor,
                        codeBackground = codeBackground,
                        depth = depth + 1,
                    )
                }
            }

            match.groupValues[3].isNotEmpty() || match.groupValues[4].isNotEmpty() -> {
                val boldText = match.groupValues[3].ifEmpty { match.groupValues[4] }
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(boldText)
                }
            }

            match.groupValues[5].isNotEmpty() -> {
                withStyle(
                    SpanStyle(
                        fontFamily = LitHubMonoFamily,
                        fontSize = 0.82.em,
                        letterSpacing = (-0.15).sp,
                        color = Color.Unspecified,
                        background = codeBackground,
                    ),
                ) {
                    append("\u200A${match.groupValues[5]}\u200A")
                }
            }

            match.groupValues[6].isNotEmpty() -> {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    append(match.groupValues[6])
                }
            }

            match.groupValues[7].isNotEmpty() -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(match.groupValues[7])
                }
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

// ---------------------------------------------------------------------------
// Thin GitHub Markdown Preprocessor
// ---------------------------------------------------------------------------

private val SOURCE_TAG_REGEX = Regex("<source\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
private val PREFERS_DARK_REGEX = Regex("prefers-color-scheme\\s*:\\s*dark", RegexOption.IGNORE_CASE)
private val PREFERS_LIGHT_REGEX = Regex("prefers-color-scheme\\s*:\\s*light", RegexOption.IGNORE_CASE)
private val IMG_TAG_REGEX = Regex("<img\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
private val DETAILS_TAG_REGEX = Regex("<(/?)details(\\b[^>]*)?>", RegexOption.IGNORE_CASE)
private val DETAILS_OPEN_ATTR_REGEX = Regex("""(?:^|\s)open(?=\s*=|\s|$)""", RegexOption.IGNORE_CASE)
private val LEADING_SUMMARY_REGEX =
    Regex(
        "^\\s*(?:<(?:dl|dd|dt|div|p|h[1-6])(?:\\s[^>]*)?>\\s*)*<summary[^>]*>([\\s\\S]*?)</summary>",
        RegexOption.IGNORE_CASE,
    )
private val MD_IMAGE_REGEX = Regex("!\\[([^\\]]*)\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)")
private val MD_LINKED_IMAGE_REGEX = Regex("\\[(!\\[[^\\]]*\\]\\([^)]+\\))\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)")
private val MD_LINK_REGEX = Regex("(?<!!)\\[([^\\]]+)\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)")
private val MENTION_REGEX = Regex("(?<![\\w/`])@([A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?)")
private val HTML_TAG_STRIP_REGEX = Regex("<[^>]+>")
private val HTML_LIST_WRAPPER_REGEX = Regex("</?(?:ul|ol)\\b[^>]*>", RegexOption.IGNORE_CASE)
private val PICTURE_TAGS = setOf("picture")
private val TABLE_TAGS = setOf("table")
private val TR_TAGS = setOf("tr")
private val CELL_TAGS = setOf("th", "td")
private val KBD_OR_CODE_TAGS = setOf("kbd", "code")
private val STRIKE_TAGS = setOf("del", "s", "strike")
private val STRONG_TAGS = setOf("strong", "b")
private val EM_TAGS = setOf("em", "i")
private val ANCHOR_TAGS = setOf("a")
private val HEADING_TAGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")
private val LI_TAGS = setOf("li")
private val HTML_HR_REGEX = Regex("<hr\\b[^>]*/?>", RegexOption.IGNORE_CASE)
private val HTML_INLINE_UNWRAP_REGEX =
    Regex(
        "</?(?:sub|sup|span|small|font|u|ins|mark|center|abbr)\\b[^>]*>",
        RegexOption.IGNORE_CASE,
    )
private val HTML_PARAGRAPH_TAG_REGEX = Regex("</?p\\b[^>]*>", RegexOption.IGNORE_CASE)
private val HTML_BLOCK_CONTAINER_TAG_REGEX =
    Regex(
        "</?(?:div|section|header|article|main|aside|footer)\\b[^>]*>",
        RegexOption.IGNORE_CASE,
    )
private val INLINE_BR_REGEX = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
private val DETAILS_WRAPPER_TAG_REGEX =
    Regex(
        "</?(?:blockquote|div|p|dl|dd|dt)(?:\\s[^>]*)?>",
        RegexOption.IGNORE_CASE,
    )
private val STANDALONE_WRAPPER_LINE_REGEX =
    Regex(
        "(?m)^[ \\t]*</?(?:h[1-6]|dl|dd|dt|div|p)(?:\\s[^>]*)?>[ \\t]*$",
        RegexOption.IGNORE_CASE,
    )
private val STANDALONE_BR_REGEX = Regex("(?m)^[ \\t]*<br\\s*/?>[ \\t]*$", RegexOption.IGNORE_CASE)
private val LEADING_BR_REGEX = Regex("^(?:\\s*<br\\s*/?>)+", RegexOption.IGNORE_CASE)
private val TRAILING_BR_REGEX = Regex("(?:<br\\s*/?>\\s*)+$", RegexOption.IGNORE_CASE)
private val EXCESS_BLANK_LINES_REGEX = Regex("\\n{3,}")
private val MD_BOLD_STAR_REGEX = Regex("\\*\\*([^*]+)\\*\\*")
private val MD_BOLD_UNDERSCORE_REGEX = Regex("__([^_]+)__")
private val MD_ITALIC_STAR_REGEX = Regex("(?<!\\w)\\*([^*\\n]+)\\*(?!\\w)")
private val MD_INLINE_CODE_STRIP_REGEX = Regex("`([^`]+)`")
private val MD_STRIKE_STRIP_REGEX = Regex("~~([^~]+)~~")
private val WHITESPACE_COLLAPSE_REGEX = Regex("\\s+")
private val GITHUB_ALERT_HEADER_REGEX =
    Regex(
        """^\s*>\s*\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)](?:\s+(.*))?\s*$""",
        RegexOption.IGNORE_CASE,
    )
private val LEADING_ALERT_EMOJI_REGEX =
    Regex(
        """^(?:\u26A0\uFE0F?|\u2139\uFE0F?|\uD83D\uDCA1|\u2757|\uD83D\uDEA8)\s+""",
    )

internal data class ParsedDetailsSummary(
    val text: String,
    val iconUrls: List<String>,
    val markdown: String = text,
)

internal fun isMarkdownCheckboxChecked(tokenText: CharSequence): Boolean = tokenText.contains("[x]", ignoreCase = true)

private fun collectMarkdownCheckboxIndexMap(state: MarkdownParseState): Map<Int, Int> {
    val root = (state as? MarkdownParseState.Success)?.node ?: return emptyMap()
    val result = HashMap<Int, Int>()
    var nextIndex = 0

    fun visit(node: ASTNode) {
        if (node.type == GFMTokenTypes.CHECK_BOX) {
            result[node.startOffset] = nextIndex++
            return
        }
        for (child in node.children) {
            visit(child)
        }
    }
    visit(root)
    return result
}

private const val MAX_ORDERED_LIST_DIGITS = 9
private const val MAX_LIST_MARKER_INDENT = 3
private const val MAX_TASK_MARKER_SPACES = 4
private const val MIN_FENCE_LENGTH = 3
private const val TAB_STOP_WIDTH = 4

/**
 * Toggles the GFM task list checkbox at [checkboxIndex] (0-based in document order) to [checked],
 * skipping fenced code blocks, indented code blocks, and inline code spans.
 * Returns [markdown] unchanged if [checkboxIndex] is out of range.
 */
fun toggleMarkdownTaskCheckbox(
    markdown: String,
    checkboxIndex: Int,
    checked: Boolean,
): String {
    val targetOffset =
        if (checkboxIndex >= 0 && markdown.isNotEmpty()) {
            findMarkdownTaskCheckboxOffsets(markdown).getOrNull(checkboxIndex)
        } else {
            null
        }
    val replacement = if (checked) 'x' else ' '
    return if (targetOffset == null || markdown[targetOffset] == replacement) {
        markdown
    } else {
        buildString(markdown.length) {
            append(markdown, 0, targetOffset)
            append(replacement)
            append(markdown, targetOffset + 1, markdown.length)
        }
    }
}

/**
 * Counts rendered GFM task list checkboxes in [markdown], skipping fenced code blocks,
 * indented code blocks, and inline code spans.
 */
fun countMarkdownTaskCheckboxes(markdown: String): Int =
    if (markdown.isEmpty()) 0 else findMarkdownTaskCheckboxOffsets(markdown).size

private data class ListMarkerMatch(
    val contentPos: Int,
    val contentColumn: Int,
    val trailingSpaceColumns: Int,
)

private class TaskCheckboxScanState {
    var inFence: Boolean = false
    var fenceChar: Char = '\u0000'
    var fenceLen: Int = 0
    var fenceQuoteDepth: Int = 0
    var prevQuoteDepth: Int = 0
    val listStack: ArrayDeque<Int> = ArrayDeque()
    val offsets: MutableList<Int> = mutableListOf()
}

private fun stripBlockquotePrefix(
    markdown: String,
    lineStart: Int,
    lineEnd: Int,
): Pair<Int, Int> {
    var pos = lineStart
    var quoteDepth = 0
    while (pos < lineEnd) {
        var spaces = 0
        var scan = pos
        while (scan < lineEnd && markdown[scan] == ' ' && spaces < MAX_LIST_MARKER_INDENT) {
            spaces++
            scan++
        }
        if (scan < lineEnd && markdown[scan] == '>') {
            quoteDepth++
            pos = scan + 1
            if (pos < lineEnd && (markdown[pos] == ' ' || markdown[pos] == '\t')) {
                pos++
            }
        } else {
            break
        }
    }
    return pos to quoteDepth
}

private fun measureLeadingIndent(
    markdown: String,
    start: Int,
    lineEnd: Int,
): Pair<Int, Int> {
    var pos = start
    var indent = 0
    while (pos < lineEnd) {
        when (markdown[pos]) {
            ' ' -> {
                indent++
                pos++
            }

            '\t' -> {
                indent += TAB_STOP_WIDTH - (indent % TAB_STOP_WIDTH)
                pos++
            }

            else -> break
        }
    }
    return pos to indent
}

private fun matchFenceOpener(
    markdown: String,
    pos: Int,
    lineEnd: Int,
): Pair<Char, Int>? {
    val ch = if (pos < lineEnd) markdown[pos] else '\u0000'
    val count = if (ch == '`' || ch == '~') countRepeatedChar(markdown, pos, lineEnd, ch) else 0
    val hasBacktickInInfo = ch == '`' && hasCharInRange(markdown, pos + count, lineEnd, '`')
    return if (count >= MIN_FENCE_LENGTH && !hasBacktickInInfo) ch to count else null
}

private fun isFenceCloser(
    markdown: String,
    pos: Int,
    lineEnd: Int,
    fenceChar: Char,
    fenceLen: Int,
): Boolean {
    val count =
        if (pos < lineEnd && markdown[pos] == fenceChar) {
            countRepeatedChar(markdown, pos, lineEnd, fenceChar)
        } else {
            0
        }
    return count >= fenceLen && isOnlySpacesOrTabs(markdown, pos + count, lineEnd)
}

private fun countRepeatedChar(
    text: String,
    start: Int,
    end: Int,
    target: Char,
): Int {
    var count = 0
    while (start + count < end && text[start + count] == target) {
        count++
    }
    return count
}

private fun hasCharInRange(
    text: String,
    start: Int,
    end: Int,
    target: Char,
): Boolean {
    for (i in start until end) {
        if (text[i] == target) return true
    }
    return false
}

private fun isOnlySpacesOrTabs(
    text: String,
    start: Int,
    end: Int,
): Boolean {
    for (i in start until end) {
        if (text[i] != ' ' && text[i] != '\t') return false
    }
    return true
}

private fun findListMarkerEnd(
    markdown: String,
    pos: Int,
    lineEnd: Int,
): Int {
    if (pos >= lineEnd) return -1
    val ch = markdown[pos]
    return when {
        ch == '-' || ch == '*' || ch == '+' -> pos + 1
        ch in '0'..'9' -> {
            var scan = pos
            while (scan < lineEnd && markdown[scan] in '0'..'9' && scan - pos < MAX_ORDERED_LIST_DIGITS) {
                scan++
            }
            if (scan < lineEnd && (markdown[scan] == '.' || markdown[scan] == ')')) scan + 1 else -1
        }

        else -> -1
    }
}

private fun matchTaskListMarker(
    markdown: String,
    pos: Int,
    lineEnd: Int,
    indent: Int,
): ListMarkerMatch? {
    val markerEnd = findListMarkerEnd(markdown, pos, lineEnd)
    val hasTrailingSpace =
        markerEnd in (pos + 1) until lineEnd &&
            (markdown[markerEnd] == ' ' || markdown[markerEnd] == '\t')
    if (!hasTrailingSpace) return null

    val markerWidth = markerEnd - pos
    var contentPos = markerEnd
    var wsCols = 0
    var col = indent + markerWidth
    while (contentPos < lineEnd && (markdown[contentPos] == ' ' || markdown[contentPos] == '\t')) {
        val step = if (markdown[contentPos] == '\t') TAB_STOP_WIDTH - (col % TAB_STOP_WIDTH) else 1
        wsCols += step
        col += step
        contentPos++
    }
    val contentColumn =
        if (wsCols > MAX_TASK_MARKER_SPACES) {
            indent + markerWidth + 1
        } else {
            indent + markerWidth + wsCols
        }
    return ListMarkerMatch(
        contentPos = contentPos,
        contentColumn = contentColumn,
        trailingSpaceColumns = wsCols,
    )
}

private fun isTaskCheckboxAt(
    markdown: String,
    cp: Int,
    lineEnd: Int,
): Boolean {
    if (cp + 3 >= lineEnd) return false
    val stateChar = markdown[cp + 1]
    val isValidState = stateChar == ' ' || stateChar == 'x' || stateChar == 'X'
    val hasTrailingWs = markdown[cp + 3] == ' ' || markdown[cp + 3] == '\t'
    return markdown[cp] == '[' && isValidState && markdown[cp + 2] == ']' && hasTrailingWs
}

private fun processTaskCheckboxLine(
    markdown: String,
    lineStart: Int,
    lineEnd: Int,
    state: TaskCheckboxScanState,
) {
    val (afterQuotes, quoteDepth) = stripBlockquotePrefix(markdown, lineStart, lineEnd)
    if (quoteDepth != state.prevQuoteDepth) {
        if (state.inFence && quoteDepth < state.fenceQuoteDepth) {
            state.inFence = false
        }
        state.listStack.clear()
        state.prevQuoteDepth = quoteDepth
    }

    val (pos, indent) = measureLeadingIndent(markdown, afterQuotes, lineEnd)
    if (state.inFence) {
        val maxFenceIndent = (state.listStack.lastOrNull() ?: 0) + MAX_LIST_MARKER_INDENT
        if (indent <= maxFenceIndent && isFenceCloser(markdown, pos, lineEnd, state.fenceChar, state.fenceLen)) {
            state.inFence = false
        }
        return
    }
    if (pos >= lineEnd) return

    while (state.listStack.isNotEmpty() && indent < state.listStack.last()) {
        state.listStack.removeLast()
    }
    val currentContentColumn = state.listStack.lastOrNull() ?: 0
    if (indent > currentContentColumn + MAX_LIST_MARKER_INDENT) return

    val fenceOpener = matchFenceOpener(markdown, pos, lineEnd)
    if (fenceOpener != null) {
        state.inFence = true
        state.fenceChar = fenceOpener.first
        state.fenceLen = fenceOpener.second
        state.fenceQuoteDepth = quoteDepth
        return
    }

    val listMatch = matchTaskListMarker(markdown, pos, lineEnd, indent) ?: return
    state.listStack.addLast(listMatch.contentColumn)
    if (listMatch.trailingSpaceColumns <= MAX_TASK_MARKER_SPACES &&
        isTaskCheckboxAt(markdown, listMatch.contentPos, lineEnd)
    ) {
        state.offsets.add(listMatch.contentPos + 1)
    }
}

internal fun findMarkdownTaskCheckboxOffsets(markdown: String): List<Int> {
    if (!markdown.contains('[')) return emptyList()
    val state = TaskCheckboxScanState()
    val len = markdown.length
    var lineStart = 0
    while (lineStart < len) {
        val nlIndex = markdown.indexOf('\n', lineStart)
        val rawLineEnd = if (nlIndex == -1) len else nlIndex
        val lineEnd =
            if (rawLineEnd > lineStart && markdown[rawLineEnd - 1] == '\r') {
                rawLineEnd - 1
            } else {
                rawLineEnd
            }
        processTaskCheckboxLine(markdown, lineStart, lineEnd, state)
        lineStart = if (nlIndex == -1) len else nlIndex + 1
    }
    return state.offsets
}

private fun assignSectionCheckboxOffsets(
    sections: List<MarkdownSection>,
    startOffset: Int = 0,
): Pair<List<MarkdownSection>, Int> {
    if (sections.isEmpty()) return emptyList<MarkdownSection>() to startOffset
    var offset = startOffset
    val updated = ArrayList<MarkdownSection>(sections.size)
    for (section in sections) {
        when (section) {
            is MarkdownSection.Content -> {
                updated += section.copy(checkboxStartIndex = offset)
                offset += countMarkdownTaskCheckboxes(section.markdown)
            }

            is MarkdownSection.Alert -> {
                updated += section.copy(checkboxStartIndex = offset)
                offset += countMarkdownTaskCheckboxes(section.body)
            }

            is MarkdownSection.Details -> {
                if (section.bodySections.isNotEmpty()) {
                    val (nestedSections, nextOffset) =
                        assignSectionCheckboxOffsets(
                            sections = section.bodySections,
                            startOffset = offset,
                        )
                    updated +=
                        section.copy(
                            bodySections = nestedSections,
                            checkboxStartIndex = offset,
                        )
                    offset = nextOffset
                } else {
                    updated += section.copy(checkboxStartIndex = offset)
                    offset += countMarkdownTaskCheckboxes(section.body)
                }
            }
        }
    }
    return updated to offset
}

private const val MIN_HTML_ENTITY_BODY_LENGTH = 2
private const val MAX_HTML_ENTITY_BODY_LENGTH = 8
private const val MAX_NAMED_HTML_ENTITY_LENGTH = 6
private const val MAX_HEX_HTML_ENTITY_DIGITS = 6
private const val MAX_DEC_HTML_ENTITY_DIGITS = 7
private const val HEX_ENTITY_RADIX = 16
private const val DEC_ENTITY_RADIX = 10

private val HTML_NAMED_ENTITIES =
    mapOf(
        "nbsp" to " ",
        "mdash" to "\u2014",
        "ndash" to "\u2013",
        "hellip" to "\u2026",
        "lsquo" to "\u2018",
        "rsquo" to "\u2019",
        "ldquo" to "\u201C",
        "rdquo" to "\u201D",
        "bull" to "\u2022",
        "middot" to "\u00B7",
        "copy" to "\u00A9",
        "reg" to "\u00AE",
        "trade" to "\u2122",
        "times" to "\u00D7",
        "rarr" to "\u2192",
        "larr" to "\u2190",
        "quot" to "\"",
        "apos" to "'",
        "lt" to "<",
        "gt" to ">",
        "amp" to "&",
    )

private fun findHtmlEntitySemicolon(
    input: String,
    ampIdx: Int,
): Int {
    val maxSemiIdx = minOf(input.length - 1, ampIdx + MAX_HTML_ENTITY_BODY_LENGTH + 1)
    var i = ampIdx + 1
    var found = -1
    while (i <= maxSemiIdx && found == -1) {
        val c = input[i]
        if (c == ';') {
            found = if (i - ampIdx - 1 >= MIN_HTML_ENTITY_BODY_LENGTH) i else -1
            break
        }
        val isAllowedChar =
            c in 'a'..'z' ||
                c in 'A'..'Z' ||
                c in '0'..'9' ||
                (c == '#' && i == ampIdx + 1)
        if (!isAllowedChar) break
        i++
    }
    return found
}

private fun parseHtmlNumericEntityCodePoint(
    input: String,
    start: Int,
    end: Int,
): Int {
    if (start >= end) return -1
    val isHex = input[start] == 'x'
    val digitStart = if (isHex) start + 1 else start
    val digitCount = end - digitStart
    val maxDigits = if (isHex) MAX_HEX_HTML_ENTITY_DIGITS else MAX_DEC_HTML_ENTITY_DIGITS
    val radix = if (isHex) HEX_ENTITY_RADIX else DEC_ENTITY_RADIX

    var value = 0
    var valid = digitCount in 1..maxDigits
    var i = digitStart
    while (valid && i < end) {
        val digit = Character.digit(input[i], radix)
        if (digit < 0) {
            valid = false
        } else {
            value = value * radix + digit
        }
        i++
    }
    return if (valid && value > 0 && Character.isValidCodePoint(value)) value else -1
}

private fun appendDecodedHtmlEntity(
    input: String,
    ampIdx: Int,
    semiIdx: Int,
    lastCopyIdx: Int,
    existingBuilder: StringBuilder?,
): StringBuilder? {
    val bodyStart = ampIdx + 1
    val bodyLen = semiIdx - bodyStart
    val firstChar = input[bodyStart]
    var result: StringBuilder? = null

    if (firstChar == '#') {
        val codePoint = parseHtmlNumericEntityCodePoint(input, bodyStart + 1, semiIdx)
        if (codePoint > 0) {
            val out = existingBuilder ?: StringBuilder(input.length)
            out.append(input, lastCopyIdx, ampIdx)
            out.appendCodePoint(codePoint)
            result = out
        }
    } else if (firstChar in 'a'..'z' && bodyLen <= MAX_NAMED_HTML_ENTITY_LENGTH) {
        val decoded = HTML_NAMED_ENTITIES[input.substring(bodyStart, semiIdx)]
        if (decoded != null) {
            val out = existingBuilder ?: StringBuilder(input.length)
            out.append(input, lastCopyIdx, ampIdx)
            out.append(decoded)
            result = out
        }
    }
    return result
}

internal fun decodeHtmlEntities(input: String): String {
    var ampIdx = input.indexOf('&')
    if (ampIdx == -1 || input.indexOf(';', ampIdx + MIN_HTML_ENTITY_BODY_LENGTH + 1) == -1) {
        return input
    }
    var sb: StringBuilder? = null
    var lastCopyIdx = 0
    val len = input.length

    while (ampIdx != -1 && ampIdx < len) {
        val semiIdx = findHtmlEntitySemicolon(input, ampIdx)
        val updated =
            if (semiIdx != -1) {
                appendDecodedHtmlEntity(input, ampIdx, semiIdx, lastCopyIdx, sb)
            } else {
                null
            }
        if (updated != null) {
            sb = updated
            lastCopyIdx = semiIdx + 1
            ampIdx = input.indexOf('&', lastCopyIdx)
        } else {
            ampIdx = input.indexOf('&', ampIdx + 1)
        }
    }

    return if (sb == null) {
        input
    } else {
        sb.append(input, lastCopyIdx, len)
        sb.toString()
    }
}

internal fun parseDetailsSummary(
    rawSummary: String,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    repoRootRawImageUrl: String? = null,
    repoRootWebUrl: String? = null,
    isDark: Boolean = false,
): ParsedDetailsSummary {
    val iconUrls = mutableListOf<String>()
    var working = stripHtmlComments(rawSummary, " ")

    working =
        IMG_TAG_REGEX.replace(working) { match ->
            val src = extractHtmlAttr(match.groupValues[1], "src")
            val resolved =
                src
                    ?.let { filterThemeUrl(it, isDark) }
                    ?.let { resolveRelativeUrl(it, baseRawImageUrl, repoRootRawImageUrl) }
                    ?.let { extractImageSizeHint(it).first }
                    ?.takeIf { isAllowedRemoteImageUrl(it) }
            if (resolved != null) {
                iconUrls += resolved
            }
            " "
        }

    working =
        MD_IMAGE_REGEX.replace(working) { match ->
            val url = match.groupValues[2]
            val resolved =
                filterThemeUrl(url, isDark)
                    ?.let { resolveRelativeUrl(it, baseRawImageUrl, repoRootRawImageUrl) }
                    ?.let { extractImageSizeHint(it).first }
                    ?.takeIf { isAllowedRemoteImageUrl(it) }
            if (resolved != null) {
                iconUrls += resolved
            }
            " "
        }

    // Preserve inline formatting in summaryMarkdown before stripping remaining tags.
    var formatted = convertInlineHtmlTags(working)
    formatted =
        replacePairedHtmlTags(formatted, ANCHOR_TAGS) { _, attrs, rawInner, _ ->
            val href = extractHtmlAttr(attrs, "href")
            val inner = rawInner.replace(HTML_TAG_STRIP_REGEX, "").trim()
            if (inner.isEmpty()) {
                ""
            } else if (href.isNullOrBlank()) {
                inner
            } else {
                val resolvedHref = resolveRelativeUrl(href, baseWebUrl, repoRootWebUrl)
                if (resolvedHref.isEmpty()) inner else "[$inner]($resolvedHref)"
            }
        }
    formatted =
        decodeHtmlEntities(formatted.replace(HTML_TAG_STRIP_REGEX, ""))
            .replace(WHITESPACE_COLLAPSE_REGEX, " ")
            .replace(MD_BOLD_STAR_REGEX) { match ->
                val inner = match.groupValues[1].trim()
                if (inner.isEmpty()) "" else "**$inner**"
            }.trim()

    val plain =
        formatted
            .replace(MD_LINK_REGEX, "$1")
            .replace(MD_BOLD_STAR_REGEX, "$1")
            .replace(MD_BOLD_UNDERSCORE_REGEX, "$1")
            .replace(MD_STRIKE_STRIP_REGEX, "$1")
            .replace(MD_INLINE_CODE_STRIP_REGEX, "$1")
            .replace(MD_ITALIC_STAR_REGEX, "$1")
            .replace(WHITESPACE_COLLAPSE_REGEX, " ")
            .trim()

    return ParsedDetailsSummary(
        text = plain.ifEmpty { "Details" },
        iconUrls = iconUrls,
        markdown = formatted.ifEmpty { "Details" },
    )
}

internal fun cleanDetailsBody(rawBody: String): String {
    val normalized = rawBody.replace("\r\n", "\n")
    val cleaned =
        transformOutsideFences(normalized) { chunk ->
            stripHtmlComments(chunk, "")
                .replace(DETAILS_WRAPPER_TAG_REGEX, "\n")
                .replace(STANDALONE_WRAPPER_LINE_REGEX, "")
                .replace(STANDALONE_BR_REGEX, "")
                .replace(EXCESS_BLANK_LINES_REGEX, "\n\n")
        }
    return cleaned
        .replace(LEADING_BR_REGEX, "")
        .replace(TRAILING_BR_REGEX, "")
        .replace(EXCESS_BLANK_LINES_REGEX, "\n\n")
        .trim()
}

private val RAW_GITHUB_URL_REGEX =
    Regex("^https?://raw\\.githubusercontent\\.com/([^/]+)/([^/]+)/(.+?)/?$", RegexOption.IGNORE_CASE)
private val GHES_RAW_URL_REGEX =
    Regex("^(https?://[^/?#]+)/([^/?#]+)/([^/?#]+)/raw/(.+?)/?$", RegexOption.IGNORE_CASE)
private val GITHUB_WEB_ROOT_REGEX =
    Regex("^(https?://[^/?#]+/[^/?#]+/[^/?#]+/(?:blob|tree|raw)/[^/?#]+)(?:/.*)?$", RegexOption.IGNORE_CASE)
private val RAW_GITHUB_ROOT_REGEX =
    Regex("^(https?://raw\\.githubusercontent\\.com/[^/]+/[^/]+/[^/]+)(?:/.*)?$", RegexOption.IGNORE_CASE)
private val GENERIC_ORIGIN_REGEX =
    Regex("^(https?://[^/]+)(?:/.*)?$", RegexOption.IGNORE_CASE)

internal fun deriveBaseWebUrl(
    baseRawImageUrl: String?,
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String? {
    val raw = baseRawImageUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val rawGitHubMatch = RAW_GITHUB_URL_REGEX.matchEntire(raw)
    return if (rawGitHubMatch != null) {
        val (owner, repo, rawTail) = rawGitHubMatch.destructured
        val refAndPath = rawTail.trim('/')
        if (refAndPath.isEmpty()) null else "https://github.com/$owner/$repo/blob/$refAndPath/"
    } else {
        val ghesRawMatch = GHES_RAW_URL_REGEX.matchEntire(raw)
        val normalizedBase =
            com.lithub.android.core.model.GitHubUrlBuilder
                .normalizeWebBaseUrl(webBaseUrl)
        val origin = ghesRawMatch?.groupValues?.get(1)?.trimEnd('/')
        if (ghesRawMatch == null || !origin.equals(normalizedBase, ignoreCase = true)) {
            null
        } else {
            val groups = ghesRawMatch.groupValues
            val owner = groups[2]
            val repo = groups[3]
            val refAndPath = groups.last().trim('/')
            if (refAndPath.isEmpty()) null else "$normalizedBase/$owner/$repo/blob/$refAndPath/"
        }
    }
}

private fun inferRepositoryRootBase(normalizedBase: String): String =
    GITHUB_WEB_ROOT_REGEX.matchEntire(normalizedBase)?.groupValues?.get(1)
        ?: RAW_GITHUB_ROOT_REGEX.matchEntire(normalizedBase)?.groupValues?.get(1)
        ?: GENERIC_ORIGIN_REGEX.matchEntire(normalizedBase)?.groupValues?.get(1)
        ?: normalizedBase

internal fun resolveRelativeUrl(
    url: String,
    baseUrl: String?,
    rootBaseUrl: String? = null,
): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty() ||
        trimmed.startsWith("#") ||
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("mailto:", ignoreCase = true) ||
        trimmed.startsWith(USER_MENTION_SCHEME, ignoreCase = true)
    ) {
        return trimmed
    }
    if (EXPLICIT_SCHEME_REGEX.containsMatchIn(trimmed)) {
        return ""
    }
    val normalizedBase = baseUrl?.trim()?.trimEnd('/') ?: return trimmed
    if (normalizedBase.isEmpty()) return trimmed

    val suffixIdx = trimmed.indexOfAny(charArrayOf('?', '#'))
    val pathPart = if (suffixIdx >= 0) trimmed.substring(0, suffixIdx) else trimmed
    val suffix = if (suffixIdx >= 0) trimmed.substring(suffixIdx) else ""

    val explicitRoot = rootBaseUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
    val rootPrefix = explicitRoot ?: inferRepositoryRootBase(normalizedBase)
    val baseSubpath =
        when {
            normalizedBase.startsWith("$rootPrefix/") -> normalizedBase.removePrefix("$rootPrefix/")
            normalizedBase == rootPrefix -> ""
            else -> ""
        }
    val effectiveRoot =
        if (normalizedBase == rootPrefix || normalizedBase.startsWith("$rootPrefix/")) {
            rootPrefix
        } else {
            normalizedBase
        }

    val isRootRelative = pathPart.startsWith("/")
    val stack = mutableListOf<String>()
    if (!isRootRelative && baseSubpath.isNotEmpty()) {
        for (seg in baseSubpath.split('/')) {
            if (seg.isNotEmpty()) stack += seg
        }
    }

    val inputSegments = (if (isRootRelative) pathPart.trimStart('/') else pathPart).split('/')
    for (seg in inputSegments) {
        when (seg) {
            "", "." -> Unit
            ".." -> if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
            else -> stack += seg
        }
    }

    val hasTrailingSlash = pathPart.endsWith("/") && stack.isNotEmpty()
    return buildString {
        append(effectiveRoot)
        if (stack.isEmpty()) {
            append('/')
        } else {
            append('/')
            append(stack.joinToString("/"))
            if (hasTrailingSlash) append('/')
        }
        append(suffix)
    }
}

@Suppress("LongParameterList")
internal fun preprocessGitHubMarkdownSections(
    rawMarkdown: String,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    repoRootRawImageUrl: String? = null,
    repoRootWebUrl: String? = null,
    isDark: Boolean = false,
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): List<MarkdownSection> {
    val normalized = rawMarkdown.replace("\r\n", "\n").trim()
    if (normalized.isEmpty()) return emptyList()

    val effectiveWebUrl = baseWebUrl ?: deriveBaseWebUrl(baseRawImageUrl, webBaseUrl)
    val effectiveRootWebUrl = repoRootWebUrl ?: deriveBaseWebUrl(repoRootRawImageUrl, webBaseUrl)
    val repoContext =
        extractGitHubRepoContext(
            effectiveWebUrl,
            effectiveRootWebUrl,
            baseRawImageUrl,
            repoRootRawImageUrl,
            webBaseUrl = webBaseUrl,
        )
    val preprocessed =
        transformOutsideFences(normalized) { chunk ->
            preprocessProseChunk(
                chunk = chunk,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = effectiveWebUrl,
                repoRootRawImageUrl = repoRootRawImageUrl,
                repoRootWebUrl = effectiveRootWebUrl,
                isDark = isDark,
                webBaseUrl = webBaseUrl,
                repoContext = repoContext,
            )
        }

    val parsedSections =
        assignSectionCheckboxOffsets(
            parseSectionsFromPreprocessed(
                preprocessed = preprocessed,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = effectiveWebUrl,
                repoRootRawImageUrl = repoRootRawImageUrl,
                repoRootWebUrl = effectiveRootWebUrl,
                isDark = isDark,
            ),
        ).first
    return assignSectionAnchors(parsedSections)
}

private data class DetailsBlockMatch(
    val range: IntRange,
    val attrs: String,
    val innerContent: String,
)

private fun findTopLevelDetailsBlocks(
    text: String,
    fenceRanges: List<IntRange>,
): List<DetailsBlockMatch> {
    val blocks = mutableListOf<DetailsBlockMatch>()
    var depth = 0
    var openStart = -1
    var openEnd = -1
    var openAttrs = ""

    for (match in DETAILS_TAG_REGEX.findAll(text)) {
        if (fenceRanges.any { match.range.first in it }) continue
        val isClosing = match.groupValues[1].isNotEmpty()
        if (!isClosing) {
            if (depth == 0) {
                openStart = match.range.first
                openEnd = match.range.last + 1
                openAttrs = match.groupValues[2]
            }
            depth++
        } else if (depth > 0) {
            depth--
            if (depth == 0 && openStart >= 0) {
                blocks +=
                    DetailsBlockMatch(
                        range = openStart..match.range.last,
                        attrs = openAttrs,
                        innerContent = text.substring(openEnd, match.range.first),
                    )
                openStart = -1
            }
        }
    }
    return blocks
}

private fun parseSectionsFromPreprocessed(
    preprocessed: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    repoRootRawImageUrl: String?,
    repoRootWebUrl: String?,
    isDark: Boolean,
): List<MarkdownSection> {
    val fenceRanges = findFencedCodeRanges(preprocessed)
    val detailsBlocks = findTopLevelDetailsBlocks(preprocessed, fenceRanges)
    val sections = mutableListOf<MarkdownSection>()
    var cursor = 0

    for (block in detailsBlocks) {
        if (block.range.first > cursor) {
            appendSplitSections(preprocessed.substring(cursor, block.range.first), sections)
        }
        val initiallyOpen = DETAILS_OPEN_ATTR_REGEX.containsMatchIn(block.attrs)
        val detailsExplicitAnchors = extractExplicitAnchorsFromAttrs(block.attrs)
        val summaryMatch = LEADING_SUMMARY_REGEX.find(block.innerContent)
        val rawSummary = summaryMatch?.groupValues?.get(1).orEmpty()
        val rawBody =
            if (summaryMatch != null) {
                block.innerContent.substring(summaryMatch.range.last + 1)
            } else {
                block.innerContent
            }
        val parsedSummary =
            parseDetailsSummary(
                rawSummary = rawSummary,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                repoRootRawImageUrl = repoRootRawImageUrl,
                repoRootWebUrl = repoRootWebUrl,
                isDark = isDark,
            )
        val body = cleanDetailsBody(rawBody)
        val bodySections =
            if (body.isNotEmpty()) {
                parseSectionsFromPreprocessed(
                    preprocessed = body,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                    repoRootRawImageUrl = repoRootRawImageUrl,
                    repoRootWebUrl = repoRootWebUrl,
                    isDark = isDark,
                )
            } else {
                emptyList()
            }
        if (body.isNotEmpty() || bodySections.isNotEmpty()) {
            sections +=
                MarkdownSection.Details(
                    summary = parsedSummary.text,
                    body = body,
                    initiallyOpen = initiallyOpen,
                    summaryIcons = parsedSummary.iconUrls,
                    bodySections = bodySections,
                    summaryMarkdown = parsedSummary.markdown,
                    anchorIds = detailsExplicitAnchors,
                )
        }
        cursor = block.range.last + 1
    }
    if (cursor < preprocessed.length) {
        appendSplitSections(preprocessed.substring(cursor), sections)
    }
    return sections
}

private fun appendSplitSections(
    text: String,
    out: MutableList<MarkdownSection>,
) {
    val trimmed =
        transformOutsideFences(text) { chunk ->
            chunk
                .replace(STANDALONE_WRAPPER_LINE_REGEX, "")
                .replace(STANDALONE_BR_REGEX, "")
                .replace(EXCESS_BLANK_LINES_REGEX, "\n\n")
        }.trim()
    if (trimmed.isEmpty()) return

    // Split on GitHub Alert callouts (> [!NOTE] .. > [!CAUTION]), top-level H2 headings,
    // and safe sub-heading / blank-line / unordered-bullet boundaries on large documents
    // outside fenced code blocks so LazyColumn never composes one huge monolithic Markdown block.
    val lines = trimmed.lines()
    val current = StringBuilder()
    var currentHasNonAnchorContent = false

    fun flushCurrent() {
        val flush = current.toString().trim()
        if (flush.isNotEmpty()) {
            out += MarkdownSection.Content(flush)
        }
        current.clear()
        currentHasNonAnchorContent = false
    }
    var inFence = false
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val stripped = line.trimStart()
        if (stripped.startsWith("```") || stripped.startsWith("~~~")) {
            inFence = !inFence
        }

        if (!inFence) {
            val alertMatch = GITHUB_ALERT_HEADER_REGEX.matchEntire(line)
            if (alertMatch != null) {
                val alertType =
                    runCatching {
                        GitHubAlertType.valueOf(alertMatch.groupValues[1].uppercase())
                    }.getOrNull()
                if (alertType != null) {
                    flushCurrent()
                    val alertLines = mutableListOf<String>()
                    val inlineBody = alertMatch.groupValues[2].trim()
                    if (inlineBody.isNotEmpty()) {
                        alertLines += inlineBody
                    }
                    i++
                    while (i < lines.size) {
                        val candidate = lines[i]
                        val candidateTrimmed = candidate.trimStart()
                        if (candidateTrimmed.startsWith(">")) {
                            alertLines += candidateTrimmed.removePrefix(">").removePrefix(" ")
                            i++
                        } else {
                            break
                        }
                    }
                    val cleanedBody =
                        alertLines
                            .joinToString("\n")
                            .trim()
                            .replaceFirst(LEADING_ALERT_EMOJI_REGEX, "")
                            .trim()
                    out +=
                        MarkdownSection.Alert(
                            type = alertType,
                            body = cleanedBody,
                        )
                    continue
                }
            }

            if (currentHasNonAnchorContent) {
                val curLen = current.length
                val nextStripped = lines.getOrNull(i + 1)?.trimStart().orEmpty()
                val shouldSplitHeading = ATX_HEADING_LINE_REGEX.containsMatchIn(stripped)
                val shouldSplitStandaloneAnchor =
                    stripped.isNotEmpty() &&
                        isOnlyAnchorSentinelContent(stripped)
                val shouldSplitBlankLine =
                    curLen >= BLANK_LINE_SECTION_SPLIT_THRESHOLD &&
                        stripped.isEmpty() &&
                        !nextStripped.startsWith("|") &&
                        !nextStripped.startsWith(">") &&
                        !ORDERED_LIST_ITEM_REGEX.containsMatchIn(nextStripped)
                val shouldSplitTopBullet =
                    curLen >= BULLET_SECTION_SPLIT_THRESHOLD &&
                        (line.startsWith("- ") || line.startsWith("* "))
                val shouldSplitFallback =
                    curLen >= FALLBACK_SECTION_SPLIT_THRESHOLD &&
                        !stripped.startsWith("|") &&
                        !ORDERED_LIST_ITEM_REGEX.containsMatchIn(stripped) &&
                        !ORDERED_LIST_ITEM_REGEX.containsMatchIn(nextStripped) &&
                        (
                            stripped.isEmpty() ||
                                stripped.startsWith(">") ||
                                stripped.startsWith("- ") ||
                                stripped.startsWith("* ")
                        )
                if (
                    shouldSplitHeading ||
                    shouldSplitStandaloneAnchor ||
                    shouldSplitBlankLine ||
                    shouldSplitTopBullet ||
                    shouldSplitFallback
                ) {
                    flushCurrent()
                    if (shouldSplitBlankLine || (shouldSplitFallback && stripped.isEmpty())) {
                        i++
                        continue
                    }
                }
            }
        }

        current.appendLine(line)
        if (!currentHasNonAnchorContent && line.isNotBlank() && !isOnlyAnchorSentinelContent(line)) {
            currentHasNonAnchorContent = true
        }
        i++
    }
    flushCurrent()
}

private val ORDERED_LIST_ITEM_REGEX = Regex("""^\d+[.)]\s+""")

private fun findFencedCodeRanges(input: String): List<IntRange> {
    if (!input.contains("```") && !input.contains("~~~")) return emptyList()
    val ranges = mutableListOf<IntRange>()
    val len = input.length
    var lineStart = 0
    var inFence = false
    var openStart = 0
    var openChar = '`'
    var openLen = 0

    while (lineStart < len) {
        val nextNewline = input.indexOf('\n', lineStart)
        val lineEnd = if (nextNewline == -1) len else nextNewline

        if (!inFence) {
            if (lineEnd < len && lineEnd - lineStart >= 3) {
                val first = input[lineStart]
                if (first == '`' || first == '~') {
                    var count = 0
                    while (lineStart + count < lineEnd && input[lineStart + count] == first) {
                        count++
                    }
                    if (count >= 3) {
                        inFence = true
                        openStart = lineStart
                        openChar = first
                        openLen = count
                    }
                }
            }
        } else {
            if (lineEnd - lineStart >= openLen) {
                var matchesFence = true
                for (k in 0 until openLen) {
                    if (input[lineStart + k] != openChar) {
                        matchesFence = false
                        break
                    }
                }
                if (matchesFence) {
                    var trailing = lineStart + openLen
                    while (trailing < lineEnd && (input[trailing] == ' ' || input[trailing] == '\t')) {
                        trailing++
                    }
                    if (trailing == lineEnd) {
                        ranges += openStart until lineEnd
                        inFence = false
                    }
                }
            }
        }

        lineStart = if (nextNewline == -1) len else nextNewline + 1
    }
    return ranges
}

private fun transformOutsideFences(
    input: String,
    transform: (String) -> String,
): String {
    val fenceRanges = findFencedCodeRanges(input)
    if (fenceRanges.isEmpty()) return transform(input)
    val result = StringBuilder(input.length)
    var lastIndex = 0
    for (range in fenceRanges) {
        if (range.first > lastIndex) {
            result.append(transform(input.substring(lastIndex, range.first)))
        }
        result.append(input, range.first, range.last + 1)
        lastIndex = range.last + 1
    }
    if (lastIndex < input.length) {
        result.append(transform(input.substring(lastIndex)))
    }
    return result.toString()
}

private fun isHtmlTagWordChar(c: Char): Boolean = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '_'

private fun stripHtmlComments(
    input: String,
    replacement: String,
): String {
    var searchStart = input.indexOf("<!--")
    if (searchStart == -1) return input
    val result = StringBuilder(input.length)
    var lastIndex = 0
    while (searchStart != -1) {
        val commentEnd = input.indexOf("-->", searchStart + 4)
        if (commentEnd == -1) break
        result.append(input, lastIndex, searchStart)
        if (replacement.isNotEmpty()) result.append(replacement)
        lastIndex = commentEnd + 3
        searchStart = input.indexOf("<!--", lastIndex)
    }
    result.append(input, lastIndex, input.length)
    return result.toString()
}

private fun replacePairedHtmlTags(
    input: String,
    tagNames: Set<String>,
    transform: (tagName: String, attrs: String, inner: String, fullMatch: String) -> String,
): String {
    var scanPos = input.indexOf('<')
    if (scanPos == -1) return input
    val result = StringBuilder(input.length)
    val exhaustedTags = HashSet<String>(tagNames.size)
    var lastCopyIndex = 0
    val len = input.length

    while (scanPos != -1 && scanPos < len) {
        var matchedTag: String? = null
        val nameStart = scanPos + 1
        for (tag in tagNames) {
            val nameEnd = nameStart + tag.length
            if (nameEnd < len &&
                input.regionMatches(nameStart, tag, 0, tag.length, ignoreCase = true) &&
                !isHtmlTagWordChar(input[nameEnd])
            ) {
                matchedTag = tag
                break
            }
        }
        if (matchedTag == null || matchedTag in exhaustedTags) {
            scanPos = input.indexOf('<', scanPos + 1)
            continue
        }
        val openTagEnd = input.indexOf('>', nameStart + matchedTag.length)
        if (openTagEnd == -1) break

        val closeTag = "</$matchedTag>"
        val closeStart = input.indexOf(closeTag, startIndex = openTagEnd + 1, ignoreCase = true)
        if (closeStart == -1) {
            exhaustedTags.add(matchedTag)
            scanPos = input.indexOf('<', scanPos + 1)
            continue
        }

        val closeEnd = closeStart + closeTag.length
        val attrs = input.substring(nameStart + matchedTag.length, openTagEnd)
        val inner = input.substring(openTagEnd + 1, closeStart)
        val fullMatch = input.substring(scanPos, closeEnd)
        result.append(input, lastCopyIndex, scanPos)
        result.append(transform(matchedTag, attrs, inner, fullMatch))
        lastCopyIndex = closeEnd
        scanPos = input.indexOf('<', closeEnd)
    }

    if (lastCopyIndex == 0) return input
    result.append(input, lastCopyIndex, len)
    return result.toString()
}

private fun forEachPairedHtmlTag(
    input: String,
    tagNames: Set<String>,
    action: (tagName: String, attrs: String, inner: String) -> Unit,
) {
    var scanPos = input.indexOf('<')
    if (scanPos == -1) return
    val exhaustedTags = HashSet<String>(tagNames.size)
    val len = input.length

    while (scanPos != -1 && scanPos < len) {
        var matchedTag: String? = null
        val nameStart = scanPos + 1
        for (tag in tagNames) {
            val nameEnd = nameStart + tag.length
            if (nameEnd < len &&
                input.regionMatches(nameStart, tag, 0, tag.length, ignoreCase = true) &&
                !isHtmlTagWordChar(input[nameEnd])
            ) {
                matchedTag = tag
                break
            }
        }
        if (matchedTag == null || matchedTag in exhaustedTags) {
            scanPos = input.indexOf('<', scanPos + 1)
            continue
        }
        val openTagEnd = input.indexOf('>', nameStart + matchedTag.length)
        if (openTagEnd == -1) break

        val closeTag = "</$matchedTag>"
        val closeStart = input.indexOf(closeTag, startIndex = openTagEnd + 1, ignoreCase = true)
        if (closeStart == -1) {
            exhaustedTags.add(matchedTag)
            scanPos = input.indexOf('<', scanPos + 1)
            continue
        }

        val attrs = input.substring(nameStart + matchedTag.length, openTagEnd)
        val inner = input.substring(openTagEnd + 1, closeStart)
        action(matchedTag, attrs, inner)
        scanPos = input.indexOf('<', closeStart + closeTag.length)
    }
}

private fun transformOutsideInlineCode(
    input: String,
    transform: (String) -> String,
): String {
    if (!input.contains('`')) return transform(input)

    // Collect all maximal backtick runs with their line index in a single O(N) pass.
    val starts = IntArrayList()
    val ends = IntArrayList()
    val lines = IntArrayList()
    var lineIndex = 0
    var i = 0
    val len = input.length
    while (i < len) {
        val c = input[i]
        if (c == '\n') {
            lineIndex++
            i++
        } else if (c == '`') {
            val runStart = i
            while (i < len && input[i] == '`') i++
            starts.add(runStart)
            ends.add(i)
            lines.add(lineIndex)
        } else {
            i++
        }
    }

    val runCount = starts.size
    if (runCount < 2) return transform(input)

    // Link each backtick run to the next run of identical length on the same line in O(runs).
    val nextSameLen = IntArray(runCount) { -1 }
    val lastSeenByLen = HashMap<Int, Int>()
    var prevLine = -1
    for (k in runCount - 1 downTo 0) {
        val runLine = lines[k]
        if (runLine != prevLine) {
            lastSeenByLen.clear()
            prevLine = runLine
        }
        val runLen = ends[k] - starts[k]
        val next = lastSeenByLen[runLen]
        if (next != null) {
            nextSameLen[k] = next
        }
        lastSeenByLen[runLen] = k
    }

    val result = StringBuilder(len)
    var lastIndex = 0
    var k = 0
    while (k < runCount) {
        val closeIdx = nextSameLen[k]
        if (closeIdx != -1) {
            val openStart = starts[k]
            val closeEnd = ends[closeIdx]
            if (openStart > lastIndex) {
                result.append(transform(input.substring(lastIndex, openStart)))
            }
            result.append(input, openStart, closeEnd)
            lastIndex = closeEnd
            k = closeIdx + 1
        } else {
            k++
        }
    }
    if (lastIndex < len) {
        result.append(transform(input.substring(lastIndex)))
    }
    return result.toString()
}

private class IntArrayList(
    initialCapacity: Int = 16,
) {
    private var data = IntArray(initialCapacity)
    var size: Int = 0
        private set

    fun add(value: Int) {
        if (size == data.size) {
            data = data.copyOf(data.size * 2)
        }
        data[size++] = value
    }

    operator fun get(index: Int): Int = data[index]
}

private fun convertInlineHtmlTags(input: String): String {
    var out = input
    out =
        replacePairedHtmlTags(out, KBD_OR_CODE_TAGS) { _, _, inner, fullMatch ->
            if (inner.contains("<details", ignoreCase = true) || inner.contains("<summary", ignoreCase = true)) {
                fullMatch
            } else {
                "`${inner.trim()}`"
            }
        }
    out =
        replacePairedHtmlTags(out, STRIKE_TAGS) { _, _, inner, fullMatch ->
            if (inner.contains("<details", ignoreCase = true) || inner.contains("<summary", ignoreCase = true)) {
                fullMatch
            } else {
                "~~$inner~~"
            }
        }
    out =
        replacePairedHtmlTags(out, STRONG_TAGS) { _, _, inner, fullMatch ->
            if (inner.contains("<details", ignoreCase = true) || inner.contains("<summary", ignoreCase = true)) {
                fullMatch
            } else {
                "**$inner**"
            }
        }
    out =
        replacePairedHtmlTags(out, EM_TAGS) { _, _, inner, fullMatch ->
            if (inner.contains("<details", ignoreCase = true) || inner.contains("<summary", ignoreCase = true)) {
                fullMatch
            } else {
                "*$inner*"
            }
        }
    return out
}

private fun convertSimpleHtmlTablesToGfm(
    input: String,
    baseWebUrl: String?,
    repoRootWebUrl: String? = null,
): String {
    if (!input.contains("<table", ignoreCase = true)) return input
    return replacePairedHtmlTags(input, TABLE_TAGS) { _, _, inner, fullMatch ->
        if (inner.contains("<table", ignoreCase = true) || inner.contains("<details", ignoreCase = true)) {
            return@replacePairedHtmlTags fullMatch
        }
        var hasHeaderTag = inner.contains("<thead", ignoreCase = true) || inner.contains("<th", ignoreCase = true)
        val rows = mutableListOf<List<String>>()
        forEachPairedHtmlTag(inner, TR_TAGS) { _, _, trInner ->
            val cells = mutableListOf<String>()
            forEachPairedHtmlTag(trInner, CELL_TAGS) { cellTag, _, cellInner ->
                if (cellTag.equals("th", ignoreCase = true)) hasHeaderTag = true
                var cell = convertInlineHtmlTags(cellInner)
                cell = convertHtmlAnchors(cell, baseWebUrl, repoRootWebUrl)
                cell =
                    cell
                        .replace(INLINE_BR_REGEX, " ")
                        .replace(HTML_INLINE_UNWRAP_REGEX, "")
                        .replace(HTML_PARAGRAPH_TAG_REGEX, " ")
                        .replace(HTML_BLOCK_CONTAINER_TAG_REGEX, " ")
                        .replace(HTML_TAG_STRIP_REGEX, "")
                        .replace("|", "\\|")
                        .replace(WHITESPACE_COLLAPSE_REGEX, " ")
                        .trim()
                cells += cell
            }
            if (cells.isNotEmpty()) {
                rows += cells
            }
        }
        if (rows.isEmpty()) return@replacePairedHtmlTags ""
        val colCount = rows.maxOf { it.size }
        val normalizedRows =
            rows.map { row ->
                if (row.size < colCount) row + List(colCount - row.size) { "" } else row
            }
        val isSingleHeaderlessRow = !hasHeaderTag && normalizedRows.size == 1
        val header = if (isSingleHeaderlessRow) List(colCount) { "" } else normalizedRows.first()
        val separator = List(colCount) { "---" }
        val bodyRows = if (isSingleHeaderlessRow) normalizedRows else normalizedRows.drop(1)
        buildString {
            append("\n\n")
            append("| ").append(header.joinToString(" | ")).append(" |\n")
            append("| ").append(separator.joinToString(" | ")).append(" |")
            for (row in bodyRows) {
                append("\n| ").append(row.joinToString(" | ")).append(" |")
            }
            append("\n\n")
        }
    }
}

private fun convertHtmlAnchors(
    input: String,
    baseWebUrl: String?,
    repoRootWebUrl: String? = null,
): String {
    if (!input.contains("<a", ignoreCase = true)) return input
    return replacePairedHtmlTags(input, ANCHOR_TAGS) { _, attrs, rawInner, fullMatch ->
        if (rawInner.contains("<details", ignoreCase = true) || rawInner.contains("<summary", ignoreCase = true)) {
            return@replacePairedHtmlTags fullMatch
        }
        val anchorPrefix = encodeAnchorSentinels(extractExplicitAnchorsFromAttrs(attrs))
        val href = extractHtmlAttr(attrs, "href")
        val cleanedInner =
            rawInner
                .replace(NEWLINE_WHITESPACE_REGEX, " ")
                .trim()
        if (cleanedInner.isEmpty()) return@replacePairedHtmlTags anchorPrefix
        if (href.isNullOrBlank()) return@replacePairedHtmlTags "$anchorPrefix$cleanedInner"
        val resolvedHref = resolveRelativeUrl(href, baseWebUrl, repoRootWebUrl)
        val linkMd = if (resolvedHref.isEmpty()) cleanedInner else "[$cleanedInner]($resolvedHref)"
        "$anchorPrefix$linkMd"
    }
}

private fun resolvePictureInnerToMarkdown(
    inner: String,
    baseRawImageUrl: String?,
    repoRootRawImageUrl: String?,
    isDark: Boolean,
): String {
    var darkSrc: String? = null
    var lightSrc: String? = null
    for (srcMatch in SOURCE_TAG_REGEX.findAll(inner)) {
        val attrs = srcMatch.groupValues[1]
        val media = extractHtmlAttr(attrs, "media").orEmpty()
        val srcset = extractHtmlAttr(attrs, "srcset")?.substringBefore(',')?.trim()?.substringBefore(' ')
        if (srcset.isNullOrEmpty()) continue
        when {
            PREFERS_DARK_REGEX.containsMatchIn(media) -> darkSrc = srcset
            PREFERS_LIGHT_REGEX.containsMatchIn(media) -> lightSrc = srcset
        }
    }
    val imgAttrs =
        IMG_TAG_REGEX
            .find(inner)
            ?.groupValues
            ?.get(1)
            .orEmpty()
    val fallbackSrc = extractHtmlAttr(imgAttrs, "src")
    val alt = extractHtmlAttr(imgAttrs, "alt").orEmpty()
    val chosen = (if (isDark) darkSrc else lightSrc) ?: fallbackSrc ?: return ""
    val resolved = resolveRelativeUrl(chosen, baseRawImageUrl, repoRootRawImageUrl)
    return if (resolved.isEmpty()) "" else "![$alt](${appendImageSizeHintFragment(resolved, imgAttrs)})"
}

private fun preprocessHtmlMediaTags(
    input: String,
    baseRawImageUrl: String?,
    repoRootRawImageUrl: String?,
    isDark: Boolean,
): String {
    var out = stripHtmlComments(input, "")
    if (!out.contains('<')) return out

    // Resolve <picture> prefers-color-scheme sources into a single markdown image.
    out =
        replacePairedHtmlTags(out, PICTURE_TAGS) { _, _, inner, _ ->
            resolvePictureInnerToMarkdown(inner, baseRawImageUrl, repoRootRawImageUrl, isDark)
        }

    // Resolve standalone HTML <img> tags (including #gh-dark/light-mode-only) into markdown images.
    if (out.contains('<')) {
        out =
            IMG_TAG_REGEX.replace(out) { match ->
                val attrs = match.groupValues[1]
                val src = extractHtmlAttr(attrs, "src") ?: return@replace ""
                val alt = extractHtmlAttr(attrs, "alt").orEmpty()
                val filtered = filterThemeUrl(src, isDark) ?: return@replace ""
                val resolved = resolveRelativeUrl(filtered, baseRawImageUrl, repoRootRawImageUrl)
                if (resolved.isEmpty()) "" else "![$alt](${appendImageSizeHintFragment(resolved, attrs)})"
            }
    }
    return out
}

@Suppress("LongMethod", "CyclomaticComplexMethod")
private fun preprocessHtmlLayoutTags(
    input: String,
    baseWebUrl: String?,
    repoRootWebUrl: String?,
): String {
    // Convert simple HTML <table> blocks into GFM pipe tables before general tag unwrapping.
    var out = convertSimpleHtmlTablesToGfm(input, baseWebUrl, repoRootWebUrl)

    // Convert common inline HTML tags (<kbd>, <code>, <del>, <s>, <strong>, <b>, <em>, <i>).
    out = convertInlineHtmlTags(out)

    // Convert HTML <a> tags (including clickable shields.io badges <a href="..."><img ...></a>).
    out = convertHtmlAnchors(out, baseWebUrl, repoRootWebUrl)
    if (!out.contains('<')) return out

    // Convert HTML thematic breaks <hr> into GFM horizontal rules.
    out = HTML_HR_REGEX.replace(out, "\n\n---\n\n")

    // Convert inline HTML headings <h1>..<h6> (skipping wrappers around <details>).
    out =
        replacePairedHtmlTags(out, HEADING_TAGS) { tagName, attrs, inner, fullMatch ->
            if (inner.contains("<details", ignoreCase = true) || inner.contains("<summary", ignoreCase = true)) {
                fullMatch
            } else {
                val level = tagName.drop(1).toIntOrNull()?.coerceIn(1, 6) ?: 2
                val headingText = inner.replace(NEWLINE_WHITESPACE_REGEX, " ").trim()
                val anchorSuffix = encodeAnchorSentinels(extractExplicitAnchorsFromAttrs(attrs))
                if (headingText.isEmpty()) {
                    anchorSuffix
                } else {
                    "\n\n${"#".repeat(level)} $headingText$anchorSuffix\n\n"
                }
            }
        }

    // Convert simple HTML lists <ul>/<ol>/<li> into Markdown bullet items.
    out =
        replacePairedHtmlTags(out, LI_TAGS) { _, _, inner, fullMatch ->
            if (inner.contains("<details", ignoreCase = true)) {
                fullMatch
            } else {
                "\n- ${inner.trim()}"
            }
        }
    out = HTML_LIST_WRAPPER_REGEX.replace(out, "\n")

    // Unwrap residual inline/block HTML layout wrappers (<p align=...>, <div align=...>, <sub>, <sup>, etc.).
    out = HTML_INLINE_UNWRAP_REGEX.replace(out, "")
    out = HTML_PARAGRAPH_TAG_REGEX.replace(out, "\n\n")
    out = HTML_BLOCK_CONTAINER_TAG_REGEX.replace(out, "\n")

    // Strip standalone <br> lines, then turn inline <br> into spaces in tables or GFM line breaks in prose.
    if (out.contains("<br", ignoreCase = true)) {
        out = STANDALONE_BR_REGEX.replace(out, "")
        if (out.contains("<br", ignoreCase = true)) {
            out =
                out.lines().joinToString("\n") { line ->
                    if (!line.contains("<br", ignoreCase = true)) {
                        line
                    } else if (line.trimStart().startsWith("|")) {
                        INLINE_BR_REGEX.replace(line, " ")
                    } else {
                        INLINE_BR_REGEX.replace(line, "  \n")
                    }
                }
        }
    }
    return out
}

@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
private fun preprocessProseChunk(
    chunk: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    repoRootRawImageUrl: String?,
    repoRootWebUrl: String?,
    isDark: Boolean,
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    repoContext: Pair<String, String>? = null,
): String =
    transformOutsideInlineCode(chunk) { segment ->
        var out =
            if (segment.contains('<')) {
                preprocessHtmlMediaTags(segment, baseRawImageUrl, repoRootRawImageUrl, isDark)
            } else {
                segment
            }

        // Resolve markdown images + #gh-dark/light-mode-only fragments.
        if (out.contains("![")) {
            out =
                MD_IMAGE_REGEX.replace(out) { match ->
                    val alt = match.groupValues[1]
                    val url = match.groupValues[2]
                    val filtered = filterThemeUrl(url, isDark) ?: return@replace ""
                    val resolved = resolveRelativeUrl(filtered, baseRawImageUrl, repoRootRawImageUrl)
                    if (resolved.isEmpty()) "" else "![$alt]($resolved)"
                }
        }

        if (out.contains('<')) {
            out = preprocessHtmlLayoutTags(out, baseWebUrl, repoRootWebUrl)
        }

        // Resolve relative markdown linked images [![alt](img)](url) and markdown links [text](url).
        if (out.contains("](")) {
            if (out.contains("![")) {
                out =
                    MD_LINKED_IMAGE_REGEX.replace(out) { match ->
                        val imgMd = match.groupValues[1]
                        val url = match.groupValues[2]
                        val resolved = resolveRelativeUrl(url, baseWebUrl, repoRootWebUrl)
                        if (resolved.isEmpty()) imgMd else "[$imgMd]($resolved)"
                    }
            }
            out =
                MD_LINK_REGEX.replace(out) { match ->
                    val text = match.groupValues[1]
                    val url = match.groupValues[2]
                    val resolved = resolveRelativeUrl(url, baseWebUrl, repoRootWebUrl)
                    if (resolved.isEmpty()) text else "[$text]($resolved)"
                }
        }

        // Convert @mentions into clickable user links (outside inline code).
        if (out.contains('@')) {
            out =
                MENTION_REGEX.replace(out) { match ->
                    val username = match.groupValues[1]
                    "[@$username]($USER_MENTION_SCHEME$username)"
                }
        }

        // Repo-aware issue/PR reference autolinking (owner/repo#123, #123, GH-123) outside links/URLs/code.
        out = autolinkGitHubIssueReferences(out, repoContext, webBaseUrl = webBaseUrl)

        // Decode HTML entities AFTER HTML tag processing so escaped tags (e.g. &lt;div&gt;) stay visible.
        out = decodeHtmlEntities(out)

        // Convert GitHub emoji shortcodes (e.g. :dizzy: -> 💫) outside code fences and inline code.
        out = GitHubEmoji.replaceShortcodes(out)

        // Ensure standalone non-badge image lines (e.g. `Text\n![screenshot](url)` in issues/PRs/READMEs)
        // become their own paragraph so MarkdownBlockImages renders them natively without inline clipping.
        out = isolateStandaloneBlockImageLines(out)

        if (out.contains("\n\n\n")) {
            out.replace(EXCESS_BLANK_LINES_REGEX, "\n\n")
        } else {
            out
        }
    }

private val STANDALONE_MD_IMAGE_LINE_REGEX =
    Regex(
        """^\s*(?:!\[[^\]]*]\(([^)\s]+)\)|\[!\[[^\]]*]\(([^)\s]+)\)]\([^)\s]+\))(?:\s+(?:!\[[^\]]*]\(([^)\s]+)\)|\[!\[[^\]]*]\(([^)\s]+)\)]\([^)\s]+\)))*\s*$""",
    )
private val MD_IMAGE_URL_EXTRACT_REGEX = Regex("""!\[[^\]]*]\(([^)\s]+)\)""")

private fun isolateStandaloneBlockImageLines(text: String): String {
    if (!text.contains("![")) return text
    val lines = text.split('\n')
    var changed = false
    val sb = StringBuilder(text.length + 32)
    for (i in lines.indices) {
        val line = lines[i]
        val trimmed = line.trim()
        val shouldIsolate =
            trimmed.isNotEmpty() &&
                !trimmed.startsWith("|") &&
                !trimmed.startsWith(">") &&
                !trimmed.startsWith("#") &&
                STANDALONE_MD_IMAGE_LINE_REGEX.matches(trimmed) &&
                MD_IMAGE_URL_EXTRACT_REGEX.findAll(trimmed).any { match ->
                    val url = match.groupValues[1]
                    isAllowedRemoteImageUrl(url) && !isLikelyBadgeUrl(url)
                }
        if (shouldIsolate) {
            val prevBlank = i == 0 || lines[i - 1].isBlank()
            val nextBlank = i == lines.lastIndex || lines[i + 1].isBlank()
            if (!prevBlank) {
                sb.append('\n')
                changed = true
            }
            sb.append(line)
            if (i < lines.lastIndex) {
                sb.append('\n')
                if (!nextBlank) {
                    sb.append('\n')
                    changed = true
                }
            }
        } else {
            sb.append(line)
            if (i < lines.lastIndex) sb.append('\n')
        }
    }
    return if (changed) sb.toString() else text
}

private const val GH_DARK_MODE_ONLY_FRAGMENT = "#gh-dark-mode-only"
private const val GH_LIGHT_MODE_ONLY_FRAGMENT = "#gh-light-mode-only"

private fun filterThemeUrl(
    url: String,
    isDark: Boolean,
): String? =
    when {
        url.endsWith(GH_DARK_MODE_ONLY_FRAGMENT, ignoreCase = true) ->
            if (isDark) url.dropLast(GH_DARK_MODE_ONLY_FRAGMENT.length) else null

        url.endsWith(GH_LIGHT_MODE_ONLY_FRAGMENT, ignoreCase = true) ->
            if (!isDark) url.dropLast(GH_LIGHT_MODE_ONLY_FRAGMENT.length) else null

        else -> url
    }

private val NEWLINE_WHITESPACE_REGEX = Regex("\\s*\\n\\s*")
private val HTML_ATTR_REGEX_CACHE = ConcurrentHashMap<String, Regex>()

private fun extractHtmlAttr(
    attrs: String,
    name: String,
): String? {
    val key = name.lowercase()
    val pattern =
        HTML_ATTR_REGEX_CACHE.computeIfAbsent(key) { attrName ->
            Regex("""\b${Regex.escape(attrName)}\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""", RegexOption.IGNORE_CASE)
        }
    val match = pattern.find(attrs) ?: return null
    return match.groupValues[1].ifEmpty { match.groupValues[2].ifEmpty { match.groupValues[3] } }
}

private val ATX_HEADING_LINE_REGEX = Regex("""^#{1,6}[ \t]+\S""")
private val ATX_HEADING_CAPTURE_REGEX = Regex("""^(#{1,6})[ \t]+(.+?)(?:[ \t]+#+[ \t]*)?$""")
private val ANCHOR_SENTINEL_REGEX = Regex("""\uE000LITHUB_ANCHOR:([^\uE001]+)\uE001""")
private val HEADING_EMPHASIS_STAR_REGEX = Regex("""\*\*(.+?)\*\*|(?<!\*)\*([^*]+)\*(?!\*)""")
private val HEADING_EMPHASIS_UNDER_REGEX =
    Regex("""(?<![A-Za-z0-9])__(.+?)__(?![A-Za-z0-9])|(?<![A-Za-z0-9])_([^_]+)_(?![A-Za-z0-9])""")
private val HEADING_INLINE_CODE_REGEX = Regex("""`([^`]+)`""")
private val HEADING_STRIKE_REGEX = Regex("""~~(.+?)~~""")
private val HEADING_MD_IMAGE_REGEX = Regex("""!\[([^\]]*)]\([^)]*\)""")

private fun extractExplicitAnchorsFromAttrs(attrs: String): List<String> {
    if (attrs.isBlank()) return emptyList()
    val anchors = LinkedHashSet<String>(2)
    extractHtmlAttr(attrs, "id")?.let(::normalizeAnchorSlug)?.takeIf { it.isNotEmpty() }?.let { anchors += it }
    extractHtmlAttr(attrs, "name")?.let(::normalizeAnchorSlug)?.takeIf { it.isNotEmpty() }?.let { anchors += it }
    return anchors.toList()
}

private fun encodeAnchorSentinels(anchors: List<String>): String {
    if (anchors.isEmpty()) return ""
    return anchors.joinToString(separator = "") { "$ANCHOR_SENTINEL_START$it$ANCHOR_SENTINEL_END" }
}

private fun isOnlyAnchorSentinelContent(text: CharSequence): Boolean {
    if (text.isEmpty() || !text.contains(ANCHOR_SENTINEL_START)) return false
    return ANCHOR_SENTINEL_REGEX.replace(text, "").isBlank()
}

private fun extractAndStripAnchorSentinels(text: String): Pair<String, List<String>> {
    if (!text.contains(ANCHOR_SENTINEL_START)) return text to emptyList()
    val anchors = mutableListOf<String>()
    val cleaned =
        ANCHOR_SENTINEL_REGEX.replace(text) { match ->
            val normalized = normalizeAnchorSlug(match.groupValues[1])
            if (normalized.isNotEmpty()) anchors += normalized
            ""
        }
    return cleaned.trim() to anchors
}

/**
 * Generates a GitHub-compatible heading anchor slug (matching `github-slugger` rules):
 * strips inline Markdown syntax, lowercases, removes punctuation while preserving Unicode
 * letters/digits, hyphens, and underscores, and replaces spaces with `-`.
 */
internal fun generateGitHubHeadingSlug(rawHeadingText: String): String {
    val plain =
        rawHeadingText
            .replace(ANCHOR_SENTINEL_REGEX, "")
            .replace(HEADING_MD_IMAGE_REGEX, "$1")
            .replace(MD_LINK_REGEX, "$1")
            .replace(HEADING_INLINE_CODE_REGEX, "$1")
            .replace(HEADING_EMPHASIS_STAR_REGEX) { it.groupValues[1].ifEmpty { it.groupValues[2] } }
            .replace(HEADING_EMPHASIS_UNDER_REGEX) { it.groupValues[1].ifEmpty { it.groupValues[2] } }
            .replace(HEADING_STRIKE_REGEX, "$1")
            .replace(HTML_TAG_STRIP_REGEX, "")
            .trim()
            .lowercase(Locale.ROOT)
    if (plain.isEmpty()) return ""

    val sb = StringBuilder(plain.length)
    var i = 0
    while (i < plain.length) {
        val cp = plain.codePointAt(i)
        val charCount = Character.charCount(cp)
        when {
            cp == ' '.code -> sb.append('-')
            cp == '-'.code || cp == '_'.code -> sb.appendCodePoint(cp)
            Character.isLetterOrDigit(cp) -> sb.appendCodePoint(cp)
        }
        i += charCount
    }
    return sb.toString()
}

private fun extractHeadingSlugsFromMarkdown(
    markdown: String,
    slugCounts: MutableMap<String, Int>,
    usedSlugs: MutableSet<String>,
): List<String> {
    if (!markdown.contains('#')) return emptyList()
    val result = mutableListOf<String>()
    var inFence = false
    for (line in markdown.lines()) {
        val stripped = line.trimStart()
        if (stripped.startsWith("```") || stripped.startsWith("~~~")) {
            inFence = !inFence
            continue
        }
        if (inFence) continue
        val match = ATX_HEADING_CAPTURE_REGEX.matchEntire(stripped) ?: continue
        val baseSlug = generateGitHubHeadingSlug(match.groupValues[2])
        if (baseSlug.isEmpty()) continue
        var candidate = baseSlug
        var count = slugCounts[baseSlug] ?: 0
        while (candidate in usedSlugs || count > 0) {
            if (count == 0) {
                count = 1
            }
            candidate = "$baseSlug-$count"
            if (candidate !in usedSlugs) {
                count++
                break
            }
            count++
        }
        slugCounts[baseSlug] = if (candidate == baseSlug) 1 else count
        usedSlugs += candidate
        result += candidate
    }
    return result
}

private fun assignSectionAnchors(sections: List<MarkdownSection>): List<MarkdownSection> {
    if (sections.isEmpty()) return sections
    val slugCounts = HashMap<String, Int>()
    val usedSlugs = HashSet<String>()

    fun indexList(items: List<MarkdownSection>): List<MarkdownSection> =
        items.map { section ->
            when (section) {
                is MarkdownSection.Content -> {
                    val (cleanedMarkdown, sentinelAnchors) = extractAndStripAnchorSentinels(section.markdown)
                    val headingSlugs = extractHeadingSlugsFromMarkdown(cleanedMarkdown, slugCounts, usedSlugs)
                    val combined =
                        LinkedHashSet<String>(
                            section.anchorIds.size + sentinelAnchors.size + headingSlugs.size,
                        )
                    section.anchorIds.forEach { combined += it }
                    sentinelAnchors.forEach { combined += it }
                    headingSlugs.forEach { combined += it }
                    section.copy(
                        markdown = cleanedMarkdown,
                        anchorIds = combined.toList(),
                    )
                }

                is MarkdownSection.Alert -> {
                    val (cleanedBody, sentinelAnchors) = extractAndStripAnchorSentinels(section.body)
                    val headingSlugs = extractHeadingSlugsFromMarkdown(cleanedBody, slugCounts, usedSlugs)
                    val combined =
                        LinkedHashSet<String>(
                            section.anchorIds.size + sentinelAnchors.size + headingSlugs.size,
                        )
                    section.anchorIds.forEach { combined += it }
                    sentinelAnchors.forEach { combined += it }
                    headingSlugs.forEach { combined += it }
                    section.copy(
                        body = cleanedBody,
                        anchorIds = combined.toList(),
                    )
                }

                is MarkdownSection.Details -> {
                    val (cleanedSummary, summarySentinels) = extractAndStripAnchorSentinels(section.summary)
                    val (cleanedSummaryMd, summaryMdSentinels) = extractAndStripAnchorSentinels(section.summaryMarkdown)
                    val (cleanedBody, bodySentinels) = extractAndStripAnchorSentinels(section.body)
                    val indexedChildren = indexList(section.bodySections)
                    val combined =
                        LinkedHashSet<String>(
                            section.anchorIds.size + summarySentinels.size + summaryMdSentinels.size +
                                bodySentinels.size,
                        )
                    section.anchorIds.forEach { combined += it }
                    summarySentinels.forEach { combined += it }
                    summaryMdSentinels.forEach { combined += it }
                    if (indexedChildren.isEmpty()) {
                        bodySentinels.forEach { combined += it }
                    }
                    section.copy(
                        summary = cleanedSummary.ifEmpty { "Details" },
                        summaryMarkdown = cleanedSummaryMd.ifEmpty { "Details" },
                        body = cleanedBody,
                        bodySections = indexedChildren,
                        anchorIds = combined.toList(),
                    )
                }
            }
        }

    return indexList(sections)
}

private val GITHUB_REPO_CONTEXT_REGEX =
    Regex(
        """^https?://([^/?#]+)/([A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?)/([A-Za-z0-9._-]+)(?:/|$)""",
        RegexOption.IGNORE_CASE,
    )

internal fun extractGitHubRepoContext(
    vararg urls: String?,
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): Pair<String, String>? {
    if (urls.any { !it.isNullOrBlank() }) {
        val configuredAuthority =
            com.lithub.android.core.model.GitHubUrlBuilder
                .normalizeWebBaseUrl(webBaseUrl)
                .substringAfter("://")
                .substringBefore('/')
                .lowercase()
        val allowedAuthorities = setOf("github.com", "www.github.com", "raw.githubusercontent.com", configuredAuthority)
        for (url in urls) {
            val trimmed = url?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            val match = GITHUB_REPO_CONTEXT_REGEX.find(trimmed) ?: continue
            val authority = match.groupValues[1].lowercase()
            if (authority !in allowedAuthorities) continue
            val owner = match.groupValues[2]
            val repo = match.groupValues[3].removeSuffix(".git")
            if (owner.isNotEmpty() && repo.isNotEmpty()) {
                return owner to repo
            }
        }
    }
    return null
}

private val ISSUE_AUTOLINK_TOKEN_REGEX =
    Regex(
        """(?<![A-Za-z0-9_./:@-])([A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?)/([A-Za-z0-9._-]{1,100})#([1-9]\d{0,8})(?![A-Za-z0-9_])|(?<![A-Za-z0-9_/-])([Gg][Hh]-([1-9]\d{0,8}))(?![A-Za-z0-9_])|(?<![A-Za-z0-9_/#&])#([1-9]\d{0,8})(?![A-Za-z0-9_])""",
    )

private const val DEFAULT_DELIMITER_STACK_CAPACITY = 16
private const val UNSEARCHED_CLOSE_ANGLE = -2
private const val HTTPS_SCHEME_PREFIX = "https://"
private const val HTTP_SCHEME_PREFIX = "http://"
private const val GH_ISSUE_PREFIX = "gh-"

/**
 * Rewrites GitHub issue/PR references (`owner/repo#123`, `GH-123`, and repo-local `#123`) into
 * Markdown links pointing to `<webBaseUrl>/<owner>/<repo>/issues/<number>`, while skipping
 * existing Markdown links/images, bare URLs, HTML/autolink angle-bracket tags, and hex color literals.
 */
internal fun autolinkGitHubIssueReferences(
    input: String,
    repoContext: Pair<String, String>?,
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String {
    if (!hasIssueAutolinkCandidate(input)) return input
    val normalizedBase =
        com.lithub.android.core.model.GitHubUrlBuilder
            .normalizeWebBaseUrl(webBaseUrl)
    val protectedRanges = findProtectedAutolinkRanges(input)
    return if (protectedRanges.isEmpty()) {
        replaceIssueReferencesInSegment(input, repoContext, normalizedBase)
    } else {
        val sb = StringBuilder(input.length + 32)
        var cursor = 0
        for (range in protectedRanges) {
            if (range.first > cursor) {
                sb.append(
                    replaceIssueReferencesInSegment(input.substring(cursor, range.first), repoContext, normalizedBase),
                )
            }
            sb.append(input, range.first, range.last + 1)
            cursor = range.last + 1
        }
        if (cursor < input.length) {
            sb.append(replaceIssueReferencesInSegment(input.substring(cursor), repoContext, normalizedBase))
        }
        sb.toString()
    }
}

private fun hasIssueAutolinkCandidate(input: String): Boolean {
    val len = input.length
    for (i in 0 until len) {
        val c = input[i]
        val isCandidate =
            when {
                c == '#' -> i + 1 < len && input[i + 1] in '1'..'9'
                c == 'g' || c == 'G' ->
                    i + GH_ISSUE_PREFIX.length < len &&
                        input[i + GH_ISSUE_PREFIX.length] in '1'..'9' &&
                        input.regionMatches(i, GH_ISSUE_PREFIX, 0, GH_ISSUE_PREFIX.length, ignoreCase = true)
                else -> false
            }
        if (isCandidate) return true
    }
    return false
}

private fun replaceIssueReferencesInSegment(
    segment: String,
    repoContext: Pair<String, String>?,
    normalizedBase: String,
): String {
    if (!hasIssueAutolinkCandidate(segment)) return segment
    return ISSUE_AUTOLINK_TOKEN_REGEX.replace(segment) { match ->
        val crossOwner = match.groupValues[1]
        val crossRepo = match.groupValues[2]
        val crossNumber = match.groupValues[3]
        if (crossOwner.isNotEmpty() && crossRepo.isNotEmpty() && crossNumber.isNotEmpty()) {
            val label = "$crossOwner/$crossRepo#$crossNumber"
            return@replace "[$label]($normalizedBase/$crossOwner/$crossRepo/issues/$crossNumber)"
        }

        val ghLabel = match.groupValues[4]
        val ghNumber = match.groupValues[5]
        if (ghLabel.isNotEmpty() && ghNumber.isNotEmpty()) {
            val ctx = repoContext ?: return@replace match.value
            return@replace "[$ghLabel]($normalizedBase/${ctx.first}/${ctx.second}/issues/$ghNumber)"
        }

        val localNumber = match.groupValues[6]
        if (localNumber.isNotEmpty()) {
            val ctx = repoContext ?: return@replace match.value
            // Guard against 6-digit / 8-digit hex color literals such as #123456 or #12345678.
            if (localNumber.length == 6 || localNumber.length == 8) return@replace match.value
            return@replace "[#$localNumber]($normalizedBase/${ctx.first}/${ctx.second}/issues/$localNumber)"
        }

        match.value
    }
}

private fun findProtectedAutolinkRanges(input: String): List<IntRange> {
    val ranges = mutableListOf<IntRange>()
    val len = input.length
    var lineStart = 0
    while (lineStart < len) {
        val newline = input.indexOf('\n', lineStart)
        val lineEnd = if (newline == -1) len else newline
        scanProtectedAutolinkLine(input, lineStart, lineEnd, ranges)
        lineStart = lineEnd + 1
    }
    return ranges
}

private fun scanProtectedAutolinkLine(
    input: String,
    lineStart: Int,
    lineEnd: Int,
    ranges: MutableList<IntRange>,
) {
    var matchingClose: IntArray? = null
    var nextCloseAngle = UNSEARCHED_CLOSE_ANGLE
    var i = lineStart
    while (i < lineEnd) {
        // 1. Markdown link or image: [label](url) or ![alt](url) or [![alt](img)](url)
        val openBracket = openBracketIndexAt(input, i, lineEnd)
        if (openBracket != -1) {
            val lineIndex = matchingClose ?: indexLineDelimiters(input, lineStart, lineEnd).also { matchingClose = it }
            val closedParen = findMatchingLinkEnd(input, openBracket, lineStart, lineEnd, lineIndex)
            if (closedParen != -1) {
                ranges += i..closedParen
                i = closedParen + 1
                continue
            }
        }

        // 2. Bare HTTP(S) URLs
        val bareUrlEnd = findBareUrlEnd(input, i, lineEnd)
        if (bareUrlEnd != -1) {
            ranges += i until bareUrlEnd
            i = bareUrlEnd
            continue
        }

        // 3. Angle-bracket autolinks or residual HTML tags <...> bounded to current line
        if (input[i] == '<' && nextCloseAngle != -1) {
            if (nextCloseAngle <= i) {
                nextCloseAngle = findNextCloseAngle(input, i + 1, lineEnd)
            }
            if (nextCloseAngle != -1) {
                ranges += i..nextCloseAngle
                i = nextCloseAngle + 1
                continue
            }
        }

        i++
    }
}

private fun openBracketIndexAt(
    input: String,
    index: Int,
    lineEnd: Int,
): Int =
    when {
        input[index] == '[' -> index
        input[index] == '!' && index + 1 < lineEnd && input[index + 1] == '[' -> index + 1
        else -> -1
    }

private fun indexLineDelimiters(
    input: String,
    lineStart: Int,
    lineEnd: Int,
): IntArray {
    val matchingClose = IntArray(lineEnd - lineStart) { -1 }
    var bracketStack = IntArray(DEFAULT_DELIMITER_STACK_CAPACITY)
    var bracketTop = 0
    var parenStack = IntArray(DEFAULT_DELIMITER_STACK_CAPACITY)
    var parenTop = 0

    var p = lineStart
    while (p < lineEnd) {
        when (input[p]) {
            '\\' -> p++
            '[' -> {
                if (bracketTop == bracketStack.size) {
                    bracketStack = bracketStack.copyOf(bracketStack.size * 2)
                }
                bracketStack[bracketTop++] = p
            }
            ']' -> {
                if (bracketTop > 0) {
                    matchingClose[bracketStack[--bracketTop] - lineStart] = p
                }
            }
            '(' -> {
                if (parenTop == parenStack.size) {
                    parenStack = parenStack.copyOf(parenStack.size * 2)
                }
                parenStack[parenTop++] = p
            }
            ')' -> {
                if (parenTop > 0) {
                    matchingClose[parenStack[--parenTop] - lineStart] = p
                }
            }
        }
        p++
    }
    return matchingClose
}

private fun findMatchingLinkEnd(
    input: String,
    openBracket: Int,
    lineStart: Int,
    lineEnd: Int,
    matchingClose: IntArray,
): Int {
    val closedBracket = matchingClose[openBracket - lineStart]
    val openParen = closedBracket + 1
    val hasParenGroup = closedBracket != -1 && openParen < lineEnd && input[openParen] == '('
    return if (hasParenGroup) matchingClose[openParen - lineStart] else -1
}

private fun findBareUrlEnd(
    input: String,
    start: Int,
    lineEnd: Int,
): Int {
    val c = input[start]
    val isHttpScheme =
        (c == 'h' || c == 'H') &&
            (
                input.regionMatches(start, HTTPS_SCHEME_PREFIX, 0, HTTPS_SCHEME_PREFIX.length, ignoreCase = true) ||
                    input.regionMatches(start, HTTP_SCHEME_PREFIX, 0, HTTP_SCHEME_PREFIX.length, ignoreCase = true)
            )
    if (!isHttpScheme) return -1
    var k = start
    while (k < lineEnd && !isBareUrlBoundary(input[k])) {
        k++
    }
    return k
}

private fun isBareUrlBoundary(c: Char): Boolean = c.isWhitespace() || c == ')' || c == '>' || c == ']'

private fun findNextCloseAngle(
    input: String,
    fromIndex: Int,
    lineEnd: Int,
): Int {
    var k = fromIndex
    while (k < lineEnd && input[k] != '>') {
        k++
    }
    return if (k < lineEnd) k else -1
}
