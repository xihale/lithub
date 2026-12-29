package com.lithub.android.feature.repo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubFreePanCodeSurface
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.rememberHighlightedCodeLines
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.designsystem.R as DesignSystemR

private class CodeSelectionState(
    initialShowAll: Boolean,
    initialRange: IntRange?,
    initialScrollToLine: Int?,
    initialScrollKey: Int,
) {
    var showAllLines by mutableStateOf(initialShowAll)
    var selectedLineRange by mutableStateOf(initialRange)
    var scrollToLine by mutableStateOf(initialScrollToLine)
    var scrollToLineKey by mutableIntStateOf(initialScrollKey)
}

@Composable
private fun rememberCodeSelectionState(
    filePath: String,
    branch: String,
    activeRef: String,
    targetStartLine: Int?,
    targetEndLine: Int?,
    targetLineRequestId: Int,
    totalLines: Int,
    initialMaxLines: Int,
): CodeSelectionState {
    val initialTargetRange =
        remember(filePath, branch, targetStartLine, targetEndLine, totalLines) {
            clampTargetLineRange(targetStartLine, targetEndLine, totalLines)
        }
    val state =
        remember(filePath, branch, activeRef) {
            CodeSelectionState(
                initialShowAll = initialTargetRange != null && (initialTargetRange.last + 1) > initialMaxLines,
                initialRange = initialTargetRange,
                initialScrollToLine = initialTargetRange?.let { it.first + 1 },
                initialScrollKey = targetLineRequestId,
            )
        }
    LaunchedEffect(filePath, branch, targetStartLine, targetEndLine, targetLineRequestId, totalLines) {
        val clamped = clampTargetLineRange(targetStartLine, targetEndLine, totalLines)
        if (clamped != null) {
            if (clamped.last + 1 > initialMaxLines) state.showAllLines = true
            state.selectedLineRange = clamped
            state.scrollToLine = clamped.first + 1
            state.scrollToLineKey = targetLineRequestId
        } else {
            state.selectedLineRange = null
            state.scrollToLine = null
        }
    }
    return state
}

@Composable
internal fun CodeTextFileViewer(
    codeFile: CodeFile,
    owner: String,
    repoName: String,
    branch: String,
    wrapLines: Boolean,
    isDark: Boolean,
    navBarBottom: Dp,
    initialMaxLines: Int,
    targetStartLine: Int?,
    targetEndLine: Int?,
    targetLineRequestId: Int,
    blameState: BlameUiState,
    onCopyLink: (permalink: String, rangeLabel: String) -> Unit,
    onCopyLines: (content: String, lineCount: Int) -> Unit,
    onOpenCommit: (String) -> Unit,
    onOpenPriorBlame: (String) -> Unit,
    onStepBackPriorBlame: () -> Unit,
    onReturnToBaseBlame: () -> Unit,
    onRetryBlame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeLines =
        blameState.overrideLines?.takeIf { blameState.isEnabled } ?: codeFile.lines
    val activeRef = blameState.activeRef.takeIf { blameState.isEnabled && it.isNotBlank() } ?: branch
    val selection =
        rememberCodeSelectionState(
            filePath = codeFile.path,
            branch = branch,
            activeRef = activeRef,
            targetStartLine = targetStartLine,
            targetEndLine = targetEndLine,
            targetLineRequestId = targetLineRequestId,
            totalLines = activeLines.size,
            initialMaxLines = initialMaxLines,
        )
    CodeTextViewerColumn(
        codeFile = codeFile,
        owner = owner,
        repoName = repoName,
        branch = branch,
        activeLines = activeLines,
        activeRef = activeRef,
        wrapLines = wrapLines,
        isDark = isDark,
        navBarBottom = navBarBottom,
        initialMaxLines = initialMaxLines,
        selection = selection,
        blameState = blameState,
        onCopyLink = onCopyLink,
        onCopyLines = onCopyLines,
        onOpenCommit = onOpenCommit,
        onOpenPriorBlame = onOpenPriorBlame,
        onStepBackPriorBlame = onStepBackPriorBlame,
        onReturnToBaseBlame = onReturnToBaseBlame,
        onRetryBlame = onRetryBlame,
        modifier = modifier,
    )
}

@Composable
private fun CodeTextViewerColumn(
    codeFile: CodeFile,
    owner: String,
    repoName: String,
    branch: String,
    activeLines: List<String>,
    activeRef: String,
    wrapLines: Boolean,
    isDark: Boolean,
    navBarBottom: Dp,
    initialMaxLines: Int,
    selection: CodeSelectionState,
    blameState: BlameUiState,
    onCopyLink: (permalink: String, rangeLabel: String) -> Unit,
    onCopyLines: (content: String, lineCount: Int) -> Unit,
    onOpenCommit: (String) -> Unit,
    onOpenPriorBlame: (String) -> Unit,
    onStepBackPriorBlame: () -> Unit,
    onReturnToBaseBlame: () -> Unit,
    onRetryBlame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalLines = activeLines.size
    val visibleLines =
        remember(activeLines, selection.showAllLines, initialMaxLines) {
            if (selection.showAllLines ||
                totalLines <= initialMaxLines
            ) {
                activeLines
            } else {
                activeLines.take(initialMaxLines)
            }
        }
    val highlightedLines =
        rememberHighlightedCodeLines(
            lines = visibleLines,
            languageOrFileName = codeFile.path.ifBlank { codeFile.language },
            isDark = isDark,
        )

    Column(modifier = modifier.fillMaxSize().background(LitHubTheme.extendedColors.codeWell)) {
        CodeTextViewerBanners(
            blameState = blameState,
            branch = branch,
            initialMaxLines = initialMaxLines,
            totalLines = totalLines,
            selection = selection,
            owner = owner,
            repoName = repoName,
            activeRef = activeRef,
            filePath = codeFile.path,
            activeLines = activeLines,
            onCopyLink = onCopyLink,
            onCopyLines = onCopyLines,
            onStepBackPriorBlame = onStepBackPriorBlame,
            onReturnToBaseBlame = onReturnToBaseBlame,
        )
        CodeTextSurfaceContent(
            blameState = blameState,
            highlightedLines = highlightedLines,
            wrapLines = wrapLines,
            selection = selection,
            visibleLineCount = visibleLines.size,
            navBarBottom = navBarBottom,
            onOpenCommit = onOpenCommit,
            onOpenPriorBlame = onOpenPriorBlame,
            onRetryBlame = onRetryBlame,
        )
    }
}

@Composable
private fun CodeTextViewerBanners(
    blameState: BlameUiState,
    branch: String,
    initialMaxLines: Int,
    totalLines: Int,
    selection: CodeSelectionState,
    owner: String,
    repoName: String,
    activeRef: String,
    filePath: String,
    activeLines: List<String>,
    onCopyLink: (permalink: String, rangeLabel: String) -> Unit,
    onCopyLines: (content: String, lineCount: Int) -> Unit,
    onStepBackPriorBlame: () -> Unit,
    onReturnToBaseBlame: () -> Unit,
) {
    if (blameState.isEnabled && blameState.priorRefStack.isNotEmpty()) {
        BlamePriorRefBanner(
            activeRef = blameState.activeRef,
            baseRef = blameState.baseRef.ifBlank { branch },
            canStepBack = blameState.priorRefStack.size > 1,
            onStepBack = onStepBackPriorBlame,
            onReturnToBase = onReturnToBaseBlame,
        )
    }
    if (!selection.showAllLines && totalLines > initialMaxLines) {
        CodeTruncationBanner(initialMaxLines, totalLines) { selection.showAllLines = true }
    }
    CodeLineSelectionBar(
        selectedLineRange = selection.selectedLineRange,
        owner = owner,
        repoName = repoName,
        activeRef = activeRef,
        filePath = filePath,
        activeLines = activeLines,
        onCopyLink = onCopyLink,
        onCopyLines = onCopyLines,
        onClearSelection = {
            selection.selectedLineRange = null
            selection.scrollToLine = null
        },
    )
}

@Composable
private fun ColumnScope.CodeTextSurfaceContent(
    blameState: BlameUiState,
    highlightedLines: List<AnnotatedString>,
    wrapLines: Boolean,
    selection: CodeSelectionState,
    visibleLineCount: Int,
    navBarBottom: Dp,
    onOpenCommit: (String) -> Unit,
    onOpenPriorBlame: (String) -> Unit,
    onRetryBlame: () -> Unit,
) {
    val onLineClick: (Int) -> Unit = { clickedIndex ->
        selection.selectedLineRange =
            toggleCodeLineSelection(selection.selectedLineRange, clickedIndex, visibleLineCount)
    }
    if (blameState.isEnabled) {
        CodeBlameSurface(
            blameState = blameState,
            highlightedLines = highlightedLines,
            wrapLines = wrapLines,
            selectedLineRange = selection.selectedLineRange,
            onLineClick = onLineClick,
            onOpenCommit = onOpenCommit,
            onOpenPriorBlame = onOpenPriorBlame,
            onRetry = onRetryBlame,
            contentPadding = PaddingValues(top = 0.dp, bottom = 24.dp + navBarBottom),
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    } else {
        LitHubFreePanCodeSurface(
            lines = highlightedLines,
            wrapLines = wrapLines,
            selectedLineRange = selection.selectedLineRange,
            onLineClick = onLineClick,
            scrollToLineIndex = selection.scrollToLine,
            scrollToLineRequestId = selection.scrollToLineKey,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = navBarBottom),
        )
    }
}

@Composable
private fun CodeTruncationBanner(
    initialMaxLines: Int,
    totalLines: Int,
    onShowAllLines: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(LitHubTheme.extendedColors.codeWell)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text =
                pluralStringResource(
                    R.plurals.repo_commits_showing_first_lines,
                    totalLines,
                    initialMaxLines,
                    totalLines,
                ),
            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        FilledTonalButton(
            onClick = onShowAllLines,
            shape = LitHubControlShape,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(
                text = pluralStringResource(R.plurals.repo_commits_show_all_lines, totalLines, totalLines),
                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
            )
        }
    }
}

@Composable
private fun CodeLineSelectionBar(
    selectedLineRange: IntRange?,
    owner: String,
    repoName: String,
    activeRef: String,
    filePath: String,
    activeLines: List<String>,
    onCopyLink: (permalink: String, rangeLabel: String) -> Unit,
    onCopyLines: (content: String, lineCount: Int) -> Unit,
    onClearSelection: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    AnimatedVisibility(
        visible = selectedLineRange != null,
        enter = LitHubMotion.expandEnter(),
        exit = LitHubMotion.collapseExit(),
    ) {
        val activeRange = selectedLineRange ?: return@AnimatedVisibility
        val rangeLabel = remember(activeRange) { formatLineRangeLabel(activeRange) }
        val lineCount = activeRange.last - activeRange.first + 1
        Column(modifier = Modifier.fillMaxWidth().background(extended.surfaceInset)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CodeLineRangeBadge(rangeLabel)
                Spacer(modifier = Modifier.weight(1f))
                CodeSelectionActionChip(
                    text = stringResource(DesignSystemR.string.designsystem_image_copy_link),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    onClick = {
                        val permalink =
                            buildCodePermalink(owner, repoName, activeRef, filePath, activeRange, webBaseUrl)
                        onCopyLink(permalink, rangeLabel)
                    },
                )
                CodeSelectionActionChip(
                    text = stringResource(R.string.repo_code_copy_lines),
                    containerColor = extended.cardSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(0.5.dp, extended.cardBorder),
                    onClick = { onCopyLines(extractSelectedLinesText(activeLines, activeRange), lineCount) },
                )
                CodeSelectionActionChip(
                    text = stringResource(R.string.repo_action_clear),
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    horizontalPadding = 8.dp,
                    onClick = onClearSelection,
                )
            }
            LitHubHairlineDivider()
        }
    }
}

@Composable
private fun CodeLineRangeBadge(rangeLabel: String) {
    Box(
        modifier =
            Modifier
                .clip(LitHubControlShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = rangeLabel,
            style = LitHubMonoMetaTextStyle.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

@Composable
private fun CodeSelectionActionChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    horizontalPadding: Dp = 10.dp,
) {
    Surface(
        onClick = onClick,
        shape = LitHubControlShape,
        color = containerColor,
        border = border,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 6.dp),
        )
    }
}
