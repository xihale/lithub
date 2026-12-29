package com.lithub.android.feature.repo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.FreePan2DController
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.litHubFreePan2DScroll
import com.lithub.android.core.designsystem.component.rememberFloatStateHorizontalScrollAdapter
import com.lithub.android.core.designsystem.component.rememberFreePan2DController
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.BlameRange
import com.lithub.android.core.designsystem.R as DesignSystemR

private const val BLAME_SKELETON_ITEM_COUNT = 8
private const val BLAME_SELECTED_ALPHA_DARK = 0.14f
private const val BLAME_SELECTED_ALPHA_LIGHT = 0.09f

@Composable
internal fun CodeBlameSurface(
    blameState: BlameUiState,
    highlightedLines: List<AnnotatedString>,
    wrapLines: Boolean,
    selectedLineRange: IntRange?,
    onLineClick: (Int) -> Unit,
    onOpenCommit: (String) -> Unit,
    onOpenPriorBlame: (String) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onOpenInBrowser: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    scrollToLineIndex: Int? = null,
    scrollToLineRequestId: Int = 0,
) {
    val visibleGroups =
        remember(blameState.ranges, highlightedLines.size) {
            buildVisibleBlameGroups(
                ranges = blameState.ranges,
                visibleLineCount = highlightedLines.size,
            )
        }

    when {
        blameState.isLoading -> {
            LitHubListSkeleton(
                itemCount = BLAME_SKELETON_ITEM_COUNT,
                modifier = modifier.fillMaxSize(),
            )
        }

        blameState.error != null -> {
            Box(modifier = modifier.fillMaxSize().padding(16.dp)) {
                LitHubErrorState(
                    error = blameState.error,
                    onRetry = onRetry,
                    secondaryActionLabel =
                        if (onOpenInBrowser != null) {
                            stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                        } else {
                            null
                        },
                    onSecondaryAction = onOpenInBrowser,
                )
            }
        }

        visibleGroups.isEmpty() -> {
            Box(modifier = modifier.fillMaxSize().padding(16.dp)) {
                LitHubEmptyState(
                    title = stringResource(R.string.repo_code_blame_empty_title),
                    subtitle = stringResource(R.string.repo_code_blame_empty_subtitle),
                    icon = LitHubIcons.Commit,
                )
            }
        }

        else -> {
            CodeBlameGroupsList(
                fileKey = blameState.fileKey,
                visibleGroups = visibleGroups,
                highlightedLines = highlightedLines,
                wrapLines = wrapLines,
                selectedLineRange = selectedLineRange,
                onLineClick = onLineClick,
                onOpenCommit = onOpenCommit,
                onOpenPriorBlame = onOpenPriorBlame,
                contentPadding = contentPadding,
                listState = listState,
                scrollToLineIndex = scrollToLineIndex,
                scrollToLineRequestId = scrollToLineRequestId,
                modifier = modifier,
            )
        }
    }
}

private data class BlameLayoutMetrics(
    val gutterWidthDp: Dp,
    val maxHorizontalScrollPx: Float,
)

@Composable
private fun rememberBlameLayoutMetrics(
    highlightedLines: List<AnnotatedString>,
    wrapLines: Boolean,
    viewportWidthPx: Int,
): BlameLayoutMetrics {
    val codeTextStyle = LitHubTheme.codeTextStyle
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val gutterWidthDp =
        remember(highlightedLines.size, codeTextStyle, density) {
            val digits =
                highlightedLines.size
                    .coerceAtLeast(1)
                    .toString()
                    .length
                    .coerceAtLeast(2)
            val measuredPx = textMeasurer.measure(text = "9".repeat(digits), style = codeTextStyle).size.width
            with(density) { measuredPx.toDp() + 18.dp }.coerceAtLeast(36.dp)
        }
    val longestLineWidthPx =
        remember(highlightedLines, codeTextStyle, wrapLines) {
            val longestLine = if (wrapLines) null else highlightedLines.maxByOrNull { it.length }
            if (longestLine.isNullOrEmpty()) {
                0
            } else {
                textMeasurer
                    .measure(text = longestLine, style = codeTextStyle, softWrap = false, maxLines = 1)
                    .size.width
            }
        }
    val gutterAndBarPx = with(density) { (gutterWidthDp + 24.dp).roundToPx() }
    val maxHorizontalScrollPx =
        remember(longestLineWidthPx, viewportWidthPx, gutterAndBarPx, wrapLines) {
            if (wrapLines || viewportWidthPx <= 0) {
                0f
            } else {
                val availableCodeWidth = (viewportWidthPx - gutterAndBarPx).coerceAtLeast(0)
                (longestLineWidthPx - availableCodeWidth).coerceAtLeast(0).toFloat()
            }
        }
    return BlameLayoutMetrics(gutterWidthDp = gutterWidthDp, maxHorizontalScrollPx = maxHorizontalScrollPx)
}

private data class BlameListRenderConfig(
    val highlightedLines: List<AnnotatedString>,
    val gutterWidthDp: Dp,
    val selectedLineRange: IntRange?,
    val wrapLines: Boolean,
    val horizontalScrollX: () -> Float,
    val onLineClick: (Int) -> Unit,
    val onOpenCommit: (String) -> Unit,
    val onOpenPriorBlame: (String) -> Unit,
)

@Composable
private fun BlameScrollEffects(
    fileKey: String?,
    scrollToLineIndex: Int?,
    scrollToLineRequestId: Int,
    visibleGroups: List<VisibleBlameGroup>,
    maxHorizontalScrollPx: Float,
    scrollXState: MutableFloatState,
    listState: LazyListState,
    freePanController: FreePan2DController,
) {
    LaunchedEffect(maxHorizontalScrollPx) {
        val current = scrollXState.floatValue
        val clamped = if (current.isFinite()) current.coerceIn(0f, maxHorizontalScrollPx) else 0f
        if (clamped != current) scrollXState.floatValue = clamped
    }

    LaunchedEffect(fileKey) {
        freePanController.cancelFlings()
        scrollXState.floatValue = 0f
        if (scrollToLineIndex == null) {
            listState.scrollToItem(0)
        }
    }

    LaunchedEffect(scrollToLineIndex, scrollToLineRequestId, visibleGroups) {
        val targetLineIndex = scrollToLineIndex ?: return@LaunchedEffect
        val targetItemIndex = resolveBlameListItemIndex(visibleGroups, targetLineIndex) ?: return@LaunchedEffect
        freePanController.cancelFlings()
        listState.scrollToItem((targetItemIndex - 1).coerceAtLeast(0))
    }
}

@Composable
private fun CodeBlameGroupsList(
    fileKey: String?,
    visibleGroups: List<VisibleBlameGroup>,
    highlightedLines: List<AnnotatedString>,
    wrapLines: Boolean,
    selectedLineRange: IntRange?,
    onLineClick: (Int) -> Unit,
    onOpenCommit: (String) -> Unit,
    onOpenPriorBlame: (String) -> Unit,
    contentPadding: PaddingValues,
    listState: LazyListState,
    scrollToLineIndex: Int?,
    scrollToLineRequestId: Int,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val colorScheme = MaterialTheme.colorScheme
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    val metrics = rememberBlameLayoutMetrics(highlightedLines, wrapLines, viewportWidthPx)
    val scrollXState = remember(fileKey, wrapLines) { mutableFloatStateOf(0f) }
    val freePanController = rememberFreePan2DController()
    val horizontalAdapter =
        rememberFloatStateHorizontalScrollAdapter(
            scrollXState = scrollXState,
            maxScrollX = { metrics.maxHorizontalScrollPx },
        )

    BlameScrollEffects(
        fileKey = fileKey,
        scrollToLineIndex = scrollToLineIndex,
        scrollToLineRequestId = scrollToLineRequestId,
        visibleGroups = visibleGroups,
        maxHorizontalScrollPx = metrics.maxHorizontalScrollPx,
        scrollXState = scrollXState,
        listState = listState,
        freePanController = freePanController,
    )

    val renderConfig =
        BlameListRenderConfig(
            highlightedLines = highlightedLines,
            gutterWidthDp = metrics.gutterWidthDp,
            selectedLineRange = selectedLineRange,
            wrapLines = wrapLines,
            horizontalScrollX = { scrollXState.floatValue },
            onLineClick = onLineClick,
            onOpenCommit = onOpenCommit,
            onOpenPriorBlame = onOpenPriorBlame,
        )

    LazyColumn(
        state = listState,
        userScrollEnabled = wrapLines,
        contentPadding = contentPadding,
        modifier =
            modifier
                .fillMaxSize()
                .background(extended.codeWell)
                .onSizeChanged { viewportWidthPx = it.width }
                .litHubFreePan2DScroll(
                    listState = listState,
                    horizontalAdapter = horizontalAdapter,
                    enabled = !wrapLines,
                    controller = freePanController,
                ),
    ) {
        visibleGroups.forEachIndexed { groupIndex, group ->
            val ageColor = blameAgeAccentColor(group.range.age, extended, colorScheme)
            blameGroupItems(groupIndex = groupIndex, group = group, ageColor = ageColor, config = renderConfig)
        }
    }
}

private fun LazyListScope.blameGroupItems(
    groupIndex: Int,
    group: VisibleBlameGroup,
    ageColor: Color,
    config: BlameListRenderConfig,
) {
    item(
        key = "blame_header_${groupIndex}_${group.range.commitSha}_${group.range.startingLine}",
        contentType = "blame_header",
    ) {
        BlameCommitHeader(
            range = group.range,
            ageColor = ageColor,
            showTopDivider = groupIndex > 0,
            onOpenCommit = config.onOpenCommit,
            onOpenPriorBlame = config.onOpenPriorBlame,
        )
    }
    val lineCount = group.lineIndices.last - group.lineIndices.first + 1
    items(
        count = lineCount,
        key = { offset -> "blame_line_${group.lineIndices.first + offset}" },
        contentType = { "blame_line" },
    ) { offset ->
        val lineIndex = group.lineIndices.first + offset
        val line = config.highlightedLines.getOrNull(lineIndex) ?: AnnotatedString("")
        val isSelected = config.selectedLineRange != null && lineIndex in config.selectedLineRange
        BlameCodeLineRow(
            line = line,
            displayLineNumber = lineIndex + 1,
            gutterWidthDp = config.gutterWidthDp,
            ageColor = ageColor,
            isSelected = isSelected,
            wrapLines = config.wrapLines,
            horizontalScrollX = config.horizontalScrollX,
            onClick = { config.onLineClick(lineIndex) },
        )
    }
}

@Composable
private fun BlameCommitHeader(
    range: BlameRange,
    ageColor: Color,
    showTopDivider: Boolean,
    onOpenCommit: (String) -> Unit,
    onOpenPriorBlame: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val unknownAuthor = stringResource(R.string.repo_code_blame_unknown_author)
    val authorDisplay = range.authorName.ifBlank { unknownAuthor }
    val relativeDate = remember(range.committedDate) { formatRelativeTime(range.committedDate) }
    val headline = range.messageHeadline.ifBlank { stringResource(R.string.repo_commits_no_message) }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(extended.surfaceInset),
    ) {
        if (showTopDivider) {
            LitHubHairlineDivider()
        }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable(role = Role.Button) { onOpenCommit(range.commitSha) }
                    .drawBehind {
                        drawRect(
                            color = ageColor,
                            topLeft = Offset.Zero,
                            size = Size(width = 4.dp.toPx(), height = size.height),
                        )
                    }.padding(start = 12.dp, end = if (range.parentCommitSha != null) 4.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BlameCommitHeaderSummary(
                avatarUrl = range.authorAvatarUrl.ifBlank { null },
                authorDisplay = authorDisplay,
                relativeDate = relativeDate,
                headline = headline,
                modifier = Modifier.weight(1f),
            )
            BlameCommitHeaderActions(
                abbreviatedSha = range.abbreviatedSha,
                parentCommitSha = range.parentCommitSha,
                onOpenPriorBlame = onOpenPriorBlame,
            )
        }
        LitHubHairlineDivider()
    }
}

@Composable
private fun BlameCommitHeaderSummary(
    avatarUrl: String?,
    authorDisplay: String,
    relativeDate: String,
    headline: String,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LitHubAvatar(
            avatarUrl = avatarUrl,
            fallbackName = authorDisplay,
            size = 20.dp,
        )
        Text(
            text = authorDisplay,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (relativeDate.isNotBlank()) {
            Text(
                text = relativeDate,
                style = MaterialTheme.typography.labelSmall,
                color = extended.textTertiary,
                maxLines = 1,
            )
        }
        Text(
            text = headline,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun BlameCommitHeaderActions(
    abbreviatedSha: String,
    parentCommitSha: String?,
    onOpenPriorBlame: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Surface(
            shape = LitHubCodeShape,
            color = extended.cardSurface,
            border = BorderStroke(0.5.dp, extended.cardBorder),
        ) {
            Text(
                text = abbreviatedSha,
                style = LitHubMonoMetaTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        if (parentCommitSha != null) {
            IconButton(onClick = { onOpenPriorBlame(parentCommitSha) }) {
                Icon(
                    imageVector = LitHubIcons.History,
                    contentDescription = stringResource(R.string.repo_code_blame_view_prior_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun BlameCodeLineRow(
    line: AnnotatedString,
    displayLineNumber: Int,
    gutterWidthDp: Dp,
    ageColor: Color,
    isSelected: Boolean,
    wrapLines: Boolean,
    horizontalScrollX: () -> Float,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val codeTextStyle = LitHubTheme.codeTextStyle
    val selectedAccent = MaterialTheme.colorScheme.primary
    val selectedAlpha = if (extended.isDark) BLAME_SELECTED_ALPHA_DARK else BLAME_SELECTED_ALPHA_LIGHT
    val bgColor = if (isSelected) selectedAccent.copy(alpha = selectedAlpha) else Color.Transparent

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(bgColor)
                .clickable(onClick = onClick)
                .padding(end = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Spacer(
            modifier =
                Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(ageColor),
        )
        Text(
            text = displayLineNumber.toString(),
            style = codeTextStyle.tabularNumbers(),
            color = if (isSelected) selectedAccent else extended.textTertiary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier =
                Modifier
                    .width(gutterWidthDp)
                    .padding(start = 6.dp, end = 10.dp),
        )
        BlameCodeLineText(
            line = line,
            wrapLines = wrapLines,
            horizontalScrollX = horizontalScrollX,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BlameCodeLineText(
    line: AnnotatedString,
    wrapLines: Boolean,
    horizontalScrollX: () -> Float,
    modifier: Modifier = Modifier,
) {
    val codeTextStyle = LitHubTheme.codeTextStyle
    val plainTextColor = MaterialTheme.colorScheme.onSurface
    if (wrapLines) {
        Text(
            text = line,
            style = codeTextStyle,
            color = plainTextColor,
            softWrap = true,
            modifier = modifier,
        )
    } else {
        Box(modifier = modifier.clipToBounds()) {
            Text(
                text = line,
                style = codeTextStyle,
                color = plainTextColor,
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Visible,
                modifier = Modifier.graphicsLayer { translationX = -horizontalScrollX() },
            )
        }
    }
}
