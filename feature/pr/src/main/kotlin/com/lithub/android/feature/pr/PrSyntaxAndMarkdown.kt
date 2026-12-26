package com.lithub.android.feature.pr

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubFreePanInlineCodeViewport
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubShimmerBox
import com.lithub.android.core.designsystem.component.LitHubShimmerGroup
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.designsystem.component.countMarkdownTaskCheckboxes
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeTheme

private val FlatTagShape = LitHubControlShape

internal fun highlightCodeSnippet(
    code: String,
    languageOrFileName: String? = null,
    isDark: Boolean,
    codeTheme: CodeTheme = CodeTheme.VITESSE,
): AnnotatedString =
    LitHubSyntaxHighlighter.highlightCode(
        code = code,
        language = LitHubSyntaxHighlighter.inferLanguage(languageOrFileName),
        isDark = isDark,
        codeTheme = codeTheme,
    )

@Composable
internal fun FlatStatusTag(
    label: String,
    tone: LitHubStatusTone,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val (container, content) =
        when (tone) {
            LitHubStatusTone.OPEN -> extended.emeraldContainer to extended.emerald
            LitHubStatusTone.MERGED -> extended.purpleContainer to extended.purple
            LitHubStatusTone.CLOSED -> extended.coralContainer to extended.coral
            LitHubStatusTone.DRAFT -> extended.subtlePill to MaterialTheme.colorScheme.onSurfaceVariant
            LitHubStatusTone.WARNING -> extended.amberContainer to extended.amber
            LitHubStatusTone.INFO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
            LitHubStatusTone.NEUTRAL -> extended.subtlePill to MaterialTheme.colorScheme.onSurfaceVariant
        }

    Row(
        modifier =
            modifier
                .background(container, FlatTagShape)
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
        modifier =
            modifier
                .background(containerColor, FlatTagShape)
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

    LitHubShimmerGroup {
        Column(modifier = modifier.fillMaxWidth()) {
            repeat(sectionCount) { index ->
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LitHubShimmerBox(
                        modifier =
                            Modifier
                                .fillMaxWidth(if (index == 0) 0.72f else 0.45f)
                                .height(if (index == 0) 20.dp else 14.dp),
                        shape = LitHubControlShape,
                    )
                    LitHubShimmerBox(
                        modifier =
                            Modifier
                                .fillMaxWidth(0.92f)
                                .height(12.dp),
                        shape = LitHubControlShape,
                    )
                    LitHubShimmerBox(
                        modifier =
                            Modifier
                                .fillMaxWidth(0.64f)
                                .height(12.dp),
                        shape = LitHubControlShape,
                    )
                }
                if (index < sectionCount - 1) {
                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

internal sealed interface PrMarkdownSegment {
    data class Markdown(
        val text: String,
    ) : PrMarkdownSegment

    data class Suggestion(
        val lines: List<String>,
    ) : PrMarkdownSegment
}

private val SuggestionFenceOpenRegex = Regex("^(`{3,})\\s*suggestion\\s*$", RegexOption.IGNORE_CASE)
private val GenericFenceRegex = Regex("^(`{3,}).*$")

internal fun parsePrMarkdownSegments(markdown: String): List<PrMarkdownSegment> {
    if (!markdown.contains("```")) {
        return listOf(PrMarkdownSegment.Markdown(markdown))
    }
    val normalized = markdown.replace("\r\n", "\n").replace('\r', '\n')
    val lines = normalized.split('\n')
    val segments = mutableListOf<PrMarkdownSegment>()
    val markdownBuffer = mutableListOf<String>()

    fun flushMarkdown() {
        val text = markdownBuffer.joinToString("\n").trim('\n')
        if (text.isNotBlank()) {
            segments.add(PrMarkdownSegment.Markdown(text))
        }
        markdownBuffer.clear()
    }

    var inOtherFenceLen = 0
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (inOtherFenceLen > 0) {
            markdownBuffer.add(line)
            if (trimmed.all { it == '`' } && trimmed.length >= inOtherFenceLen) {
                inOtherFenceLen = 0
            }
            i++
            continue
        }

        val suggestionMatch = SuggestionFenceOpenRegex.matchEntire(trimmed)
        if (suggestionMatch != null) {
            val fenceLen = suggestionMatch.groupValues[1].length
            val suggestionLines = mutableListOf<String>()
            var closed = false
            var j = i + 1
            while (j < lines.size) {
                val innerTrimmed = lines[j].trim()
                if (innerTrimmed.all { it == '`' } && innerTrimmed.length >= fenceLen) {
                    closed = true
                    break
                }
                suggestionLines.add(lines[j])
                j++
            }
            if (closed) {
                flushMarkdown()
                segments.add(PrMarkdownSegment.Suggestion(suggestionLines))
                i = j + 1
                continue
            } else {
                // Unclosed fence: keep as plain markdown
                markdownBuffer.add(line)
                i++
                continue
            }
        }

        val genericMatch = GenericFenceRegex.matchEntire(trimmed)
        if (genericMatch != null) {
            inOtherFenceLen = genericMatch.groupValues[1].length
        }
        markdownBuffer.add(line)
        i++
    }

    flushMarkdown()
    return if (segments.isEmpty()) listOf(PrMarkdownSegment.Markdown(markdown)) else segments
}

internal fun buildSuggestionMarkdownBlock(lines: List<String>): String {
    val body = lines.joinToString("\n")
    return "```suggestion\n$body\n```"
}

@Composable
internal fun CollapsibleLitHubMarkdown(
    markdown: String,
    stateKey: String,
    modifier: Modifier = Modifier,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
    contentHorizontalPadding: Dp = 16.dp,
    onLinkClick: (String) -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onTaskCheckboxToggle: ((Int, Boolean) -> Unit)? = null,
) {
    LitHubMarkdown(
        markdown = markdown,
        modifier = modifier.fillMaxWidth(),
        baseRawImageUrl = baseRawImageUrl,
        baseWebUrl = baseWebUrl,
        pageWebUrl = pageWebUrl,
        contentHorizontalPadding = contentHorizontalPadding,
        onLinkClick = onLinkClick,
        onUserClick = onUserClick,
        onTaskCheckboxToggle = onTaskCheckboxToggle,
    )
}

internal fun LazyListScope.prMarkdownWithSuggestionsItems(
    segments: List<PrMarkdownSegment>,
    keyPrefix: String = "pr-md",
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
    contentHorizontalPadding: Dp = 16.dp,
    onLinkClick: (String) -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onTaskCheckboxToggle: ((Int, Boolean) -> Unit)? = null,
) {
    var checkboxOffset = 0
    segments.forEachIndexed { index, segment ->
        val isLast = index == segments.lastIndex
        when (segment) {
            is PrMarkdownSegment.Markdown -> {
                val segmentOffset = checkboxOffset
                checkboxOffset += countMarkdownTaskCheckboxes(segment.text)
                val segmentToggle: ((Int, Boolean) -> Unit)? =
                    onTaskCheckboxToggle?.let { toggle ->
                        { localIndex, checked -> toggle(segmentOffset + localIndex, checked) }
                    }
                item(
                    key = "${keyPrefix}_md_$index",
                    contentType = "pr_markdown_segment",
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (isLast) 0.dp else 8.dp),
                    ) {
                        LitHubMarkdown(
                            markdown = segment.text,
                            baseRawImageUrl = baseRawImageUrl,
                            baseWebUrl = baseWebUrl,
                            pageWebUrl = pageWebUrl,
                            contentHorizontalPadding = contentHorizontalPadding,
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                            onTaskCheckboxToggle = segmentToggle,
                        )
                    }
                }
            }

            is PrMarkdownSegment.Suggestion -> {
                item(
                    key = "${keyPrefix}_suggestion_$index",
                    contentType = "pr_suggestion_segment",
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = contentHorizontalPadding,
                                    end = contentHorizontalPadding,
                                    bottom = if (isLast) 0.dp else 8.dp,
                                ),
                    ) {
                        SuggestedChangeCard(lines = segment.lines)
                    }
                }
            }
        }
    }
}

@Immutable
internal sealed interface SuggestionCardActionState {
    data object ReadOnly : SuggestionCardActionState

    data class Available(
        val onCommitClick: () -> Unit,
    ) : SuggestionCardActionState

    data class Disabled(
        val reason: String,
    ) : SuggestionCardActionState

    data object Committed : SuggestionCardActionState
}

@Composable
internal fun PrMarkdownWithSuggestions(
    markdown: String,
    modifier: Modifier = Modifier,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    pageWebUrl: String? = null,
    onLinkClick: (String) -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onTaskCheckboxToggle: ((Int, Boolean) -> Unit)? = null,
    suggestionActionProvider: ((suggestionIndex: Int, lines: List<String>) -> SuggestionCardActionState)? = null,
) {
    val segments = remember(markdown) { parsePrMarkdownSegments(markdown) }
    if (segments.size == 1 && segments[0] is PrMarkdownSegment.Markdown) {
        LitHubMarkdown(
            markdown = markdown,
            modifier = modifier,
            baseRawImageUrl = baseRawImageUrl,
            baseWebUrl = baseWebUrl,
            pageWebUrl = pageWebUrl,
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
            onTaskCheckboxToggle = onTaskCheckboxToggle,
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        var checkboxOffset = 0
        var suggestionIndex = 0
        segments.forEach { segment ->
            when (segment) {
                is PrMarkdownSegment.Markdown -> {
                    val segmentOffset = checkboxOffset
                    checkboxOffset += countMarkdownTaskCheckboxes(segment.text)
                    val segmentToggle: ((Int, Boolean) -> Unit)? =
                        onTaskCheckboxToggle?.let { toggle ->
                            { localIndex, checked -> toggle(segmentOffset + localIndex, checked) }
                        }
                    LitHubMarkdown(
                        markdown = segment.text,
                        baseRawImageUrl = baseRawImageUrl,
                        baseWebUrl = baseWebUrl,
                        pageWebUrl = pageWebUrl,
                        onLinkClick = onLinkClick,
                        onUserClick = onUserClick,
                        onTaskCheckboxToggle = segmentToggle,
                    )
                }

                is PrMarkdownSegment.Suggestion -> {
                    val currentSuggestionIndex = suggestionIndex++
                    val actionState =
                        suggestionActionProvider?.invoke(currentSuggestionIndex, segment.lines)
                            ?: SuggestionCardActionState.ReadOnly
                    SuggestedChangeCard(
                        lines = segment.lines,
                        actionState = actionState,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SuggestedChangeCard(
    lines: List<String>,
    modifier: Modifier = Modifier,
    actionState: SuggestionCardActionState = SuggestionCardActionState.ReadOnly,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = LitHubCodeShape,
        color = extended.codeWell,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(extended.emeraldContainer.copy(alpha = 0.45f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Code,
                        contentDescription = null,
                        tint = extended.emerald,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.pr_suggested_change),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = extended.emerald,
                    )
                }

                when (actionState) {
                    SuggestionCardActionState.ReadOnly,
                    is SuggestionCardActionState.Available,
                    -> Unit

                    SuggestionCardActionState.Committed -> {
                        FlatStatusTag(
                            label = stringResource(R.string.pr_suggestion_committed),
                            tone = LitHubStatusTone.OPEN,
                            leadingIcon = {
                                Icon(
                                    imageVector = LitHubIcons.CheckCircle,
                                    contentDescription = null,
                                    tint = extended.emerald,
                                    modifier = Modifier.size(12.dp),
                                )
                            },
                        )
                    }

                    is SuggestionCardActionState.Disabled -> {
                        FlatInlineTag(
                            text = actionState.reason,
                            containerColor = extended.surfaceInset.copy(alpha = 0.85f),
                            contentColor = extended.textTertiary,
                        )
                    }
                }
            }
            if (lines.isEmpty()) {
                Text(
                    text = stringResource(R.string.pr_delete_selected_lines),
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = extended.textTertiary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            } else {
                LitHubFreePanInlineCodeViewport(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                ) {
                    val codeTextStyle = LitHubTheme.codeTextStyle
                    Column {
                        lines.forEach { line ->
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .background(extended.diffAddBackground)
                                        .padding(horizontal = 10.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "+",
                                    style = codeTextStyle.copy(fontWeight = FontWeight.Bold),
                                    color = extended.emerald,
                                    modifier = Modifier.width(14.dp),
                                    maxLines = 1,
                                )
                                Text(
                                    text = line.replace("\t", "    "),
                                    style = codeTextStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    softWrap = false,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            if (actionState is SuggestionCardActionState.Available) {
                LitHubHairlineDivider()
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(
                                role = Role.Button,
                                onClick = actionState.onCommitClick,
                            ).padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Commit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.pr_commit_suggestion),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
