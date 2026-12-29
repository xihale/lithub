package com.lithub.android.feature.repo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenScrollChromeState
import com.lithub.android.core.designsystem.component.rememberHighlightedCodeLines
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.designsystem.R as DesignSystemR

private const val CODE_VIEWER_INITIAL_MAX_LINES = 2000

private class CodeSourceViewState(
    initialShowAll: Boolean,
    initialSelection: IntRange?,
    initialScrollLine: Int?,
    initialScrollKey: Int,
) {
    var showAllLines by mutableStateOf(initialShowAll)
    var selectedLineRange by mutableStateOf(initialSelection)
    var scrollToLine by mutableStateOf(initialScrollLine)
    var scrollToLineKey by mutableIntStateOf(initialScrollKey)

    fun applyTargetRange(
        clamped: IntRange?,
        requestId: Int,
    ) {
        if (clamped != null) {
            if (clamped.last + 1 > CODE_VIEWER_INITIAL_MAX_LINES) showAllLines = true
            selectedLineRange = clamped
            scrollToLine = clamped.first
            scrollToLineKey = requestId
        } else {
            selectedLineRange = null
            scrollToLine = null
        }
    }

    fun clearSelection() {
        selectedLineRange = null
        scrollToLine = null
    }
}

private class CodeSourcePresentation(
    val viewState: CodeSourceViewState,
    val visibleLines: List<String>,
    val highlightedLines: List<AnnotatedString>,
)

@Composable
private fun rememberCodeSourcePresentation(
    codeFile: CodeFile,
    activeLines: List<String>,
    branch: String,
    activeRef: String,
    targetStartLine: Int?,
    targetEndLine: Int?,
    targetLineRequestId: Int,
    isDark: Boolean,
): CodeSourcePresentation {
    val totalLines = activeLines.size
    val initialTargetRange =
        remember(codeFile.path, branch, targetStartLine, targetEndLine, totalLines) {
            clampTargetLineRange(targetStartLine, targetEndLine, totalLines)
        }
    val viewState =
        remember(codeFile.path, branch, activeRef) {
            CodeSourceViewState(
                initialShowAll =
                    initialTargetRange != null && (initialTargetRange.last + 1) > CODE_VIEWER_INITIAL_MAX_LINES,
                initialSelection = initialTargetRange,
                initialScrollLine = initialTargetRange?.first,
                initialScrollKey = targetLineRequestId,
            )
        }
    LaunchedEffect(codeFile.path, branch, targetStartLine, targetEndLine, targetLineRequestId, totalLines) {
        viewState.applyTargetRange(
            clampTargetLineRange(targetStartLine, targetEndLine, totalLines),
            targetLineRequestId,
        )
    }
    val visibleLines =
        remember(activeLines, viewState.showAllLines) {
            if (viewState.showAllLines || totalLines <= CODE_VIEWER_INITIAL_MAX_LINES) {
                activeLines
            } else {
                activeLines.take(CODE_VIEWER_INITIAL_MAX_LINES)
            }
        }
    val highlightedLines =
        rememberHighlightedCodeLines(
            lines = visibleLines,
            languageOrFileName = codeFile.path.ifBlank { codeFile.language },
            isDark = isDark,
        )
    return CodeSourcePresentation(viewState, visibleLines, highlightedLines)
}

internal fun resolveActiveCodeLines(
    codeFileLines: List<String>,
    blameState: BlameUiState,
): List<String> =
    when {
        !blameState.isEnabled -> codeFileLines
        blameState.priorRefStack.isNotEmpty() -> blameState.overrideLines.orEmpty()
        else -> blameState.overrideLines ?: codeFileLines
    }

@Composable
internal fun CodeSourceViewer(
    codeFile: CodeFile,
    owner: String,
    repoName: String,
    branch: String,
    wrapLines: Boolean,
    targetStartLine: Int?,
    targetEndLine: Int?,
    targetLineRequestId: Int,
    navBarBottom: Dp,
    onCopyLink: (permalink: String, rangeLabel: String) -> Unit,
    onCopyLines: (content: String, lineCount: Int) -> Unit,
    onOpenUrl: (String) -> Unit,
    blameState: BlameUiState,
    onOpenCommit: (String) -> Unit,
    onOpenPriorBlame: (String) -> Unit,
    onStepBackPriorBlame: () -> Unit,
    onReturnToBaseBlame: () -> Unit,
    onRetryBlame: () -> Unit,
    modifier: Modifier = Modifier,
    scrollChromeState: ZenScrollChromeState? = null,
) {
    val extended = LitHubTheme.extendedColors
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val activeLines = resolveActiveCodeLines(codeFileLines = codeFile.lines, blameState = blameState)
    val activeRef = blameState.activeRef.takeIf { blameState.isEnabled && it.isNotBlank() } ?: branch
    val presentation =
        rememberCodeSourcePresentation(
            codeFile,
            activeLines,
            branch,
            activeRef,
            targetStartLine,
            targetEndLine,
            targetLineRequestId,
            extended.isDark,
        )
    val viewState = presentation.viewState
    val onOpenBlameInBrowser =
        rememberBlameBrowserOpener(owner, repoName, activeRef, codeFile.path, webBaseUrl, onOpenUrl)
    Column(modifier = modifier.fillMaxSize().background(extended.codeWell)) {
        CodeSourceBanners(
            blameState,
            branch,
            viewState.showAllLines,
            activeLines.size,
            onStepBackPriorBlame,
            onReturnToBaseBlame,
        ) { viewState.showAllLines = true }
        CodeSelectionActionBar(
            selectedLineRange = viewState.selectedLineRange,
            onCopyLink = { range, label ->
                onCopyLink(buildCodePermalink(owner, repoName, activeRef, codeFile.path, range, webBaseUrl), label)
            },
            onCopyLines = { range ->
                onCopyLines(extractSelectedLinesText(activeLines, range), range.last - range.first + 1)
            },
            onClear = viewState::clearSelection,
        )
        CodeSourceContentSurface(
            blameState = blameState,
            highlightedLines = presentation.highlightedLines,
            wrapLines = wrapLines,
            selectedLineRange = viewState.selectedLineRange,
            scrollToLine = viewState.scrollToLine,
            scrollToLineKey = viewState.scrollToLineKey,
            navBarBottom = navBarBottom,
            onLineClick = { clickedIndex ->
                viewState.selectedLineRange =
                    toggleCodeLineSelection(viewState.selectedLineRange, clickedIndex, presentation.visibleLines.size)
            },
            onOpenCommit = onOpenCommit,
            onOpenPriorBlame = onOpenPriorBlame,
            onRetryBlame = onRetryBlame,
            onOpenBlameInBrowser = onOpenBlameInBrowser,
            modifier = Modifier.fillMaxWidth().weight(1f),
            scrollChromeState = scrollChromeState,
        )
    }
}

@Composable
private fun CodeSourceBanners(
    blameState: BlameUiState,
    branch: String,
    showAllLines: Boolean,
    totalLines: Int,
    onStepBackPriorBlame: () -> Unit,
    onReturnToBaseBlame: () -> Unit,
    onShowAll: () -> Unit,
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
    if (!showAllLines && totalLines > CODE_VIEWER_INITIAL_MAX_LINES) {
        CodeTruncationBanner(totalLines = totalLines, onShowAll = onShowAll)
    }
}

@Composable
private fun CodeTruncationBanner(
    totalLines: Int,
    onShowAll: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(extended.codeWell)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text =
                pluralStringResource(
                    R.plurals.repo_commits_showing_first_lines,
                    totalLines,
                    CODE_VIEWER_INITIAL_MAX_LINES,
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
            onClick = onShowAll,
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
private fun CodeSelectionActionBar(
    selectedLineRange: IntRange?,
    onCopyLink: (IntRange, String) -> Unit,
    onCopyLines: (IntRange) -> Unit,
    onClear: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    AnimatedVisibility(
        visible = selectedLineRange != null,
        enter = LitHubMotion.expandEnter(),
        exit = LitHubMotion.collapseExit(),
    ) {
        val activeRange = selectedLineRange ?: return@AnimatedVisibility
        val rangeLabel = remember(activeRange) { formatLineRangeLabel(activeRange) }
        Column(modifier = Modifier.fillMaxWidth().background(extended.surfaceInset)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
                Spacer(modifier = Modifier.weight(1f))
                CodeSelectionActionChip(
                    label = stringResource(DesignSystemR.string.designsystem_image_copy_link),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    onClick = { onCopyLink(activeRange, rangeLabel) },
                )
                CodeSelectionActionChip(
                    label = stringResource(R.string.repo_code_copy_lines),
                    containerColor = extended.cardSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(0.5.dp, extended.cardBorder),
                    onClick = { onCopyLines(activeRange) },
                )
                CodeSelectionActionChip(
                    label = stringResource(R.string.repo_action_clear),
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    horizontalPadding = 8.dp,
                    onClick = onClear,
                )
            }
            LitHubHairlineDivider()
        }
    }
}

@Composable
private fun CodeSelectionActionChip(
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    border: BorderStroke? = null,
    horizontalPadding: Dp = 10.dp,
) {
    Surface(
        onClick = onClick,
        shape = LitHubControlShape,
        color = containerColor,
        border = border,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 6.dp),
        )
    }
}

@Composable
private fun rememberBlameBrowserOpener(
    owner: String,
    repoName: String,
    blameRef: String,
    filePath: String,
    webBaseUrl: String,
    onOpenUrl: (String) -> Unit,
): (() -> Unit)? {
    val externalUrlOpener = LocalExternalUrlOpener.current
    val blameWebUrl =
        remember(owner, repoName, blameRef, filePath, webBaseUrl) {
            if (owner.isNotBlank() && repoName.isNotBlank() && filePath.isNotBlank()) {
                GitHubUrlBuilder.blameUrl(
                    owner = owner,
                    repo = repoName,
                    ref = blameRef,
                    path = filePath.trimStart('/'),
                    webBaseUrl = webBaseUrl,
                )
            } else {
                ""
            }
        }
    return blameWebUrl.takeIf { it.isNotBlank() }?.let { url ->
        { externalUrlOpener?.invoke(url) ?: onOpenUrl(url) }
    }
}

@Composable
private fun CodeSourceContentSurface(
    blameState: BlameUiState,
    highlightedLines: List<AnnotatedString>,
    wrapLines: Boolean,
    selectedLineRange: IntRange?,
    scrollToLine: Int?,
    scrollToLineKey: Int,
    navBarBottom: Dp,
    onLineClick: (Int) -> Unit,
    onOpenCommit: (String) -> Unit,
    onOpenPriorBlame: (String) -> Unit,
    onRetryBlame: () -> Unit,
    onOpenBlameInBrowser: (() -> Unit)?,
    modifier: Modifier = Modifier,
    scrollChromeState: ZenScrollChromeState? = null,
) {
    if (blameState.isEnabled) {
        val blameListState = rememberLazyListState()
        if (scrollChromeState != null) {
            SyncZenChromeAtTop(listState = blameListState, chromeState = scrollChromeState)
        }
        CodeBlameSurface(
            blameState = blameState,
            highlightedLines = highlightedLines,
            wrapLines = wrapLines,
            selectedLineRange = selectedLineRange,
            onLineClick = onLineClick,
            onOpenCommit = onOpenCommit,
            onOpenPriorBlame = onOpenPriorBlame,
            onRetry = onRetryBlame,
            onOpenInBrowser = onOpenBlameInBrowser,
            contentPadding = PaddingValues(top = 0.dp, bottom = 24.dp + navBarBottom),
            listState = blameListState,
            scrollToLineIndex = scrollToLine,
            scrollToLineRequestId = scrollToLineKey,
            modifier = modifier,
        )
    } else {
        val codeListState = rememberLazyListState()
        if (scrollChromeState != null) {
            SyncZenChromeAtTop(listState = codeListState, chromeState = scrollChromeState)
        }
        LitHubFreePanCodeSurface(
            lines = highlightedLines,
            wrapLines = wrapLines,
            selectedLineRange = selectedLineRange,
            onLineClick = onLineClick,
            listState = codeListState,
            scrollToLineIndex = scrollToLine,
            scrollToLineRequestId = scrollToLineKey,
            modifier = modifier.padding(bottom = navBarBottom),
        )
    }
}
