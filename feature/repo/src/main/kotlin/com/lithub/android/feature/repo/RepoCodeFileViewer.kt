package com.lithub.android.feature.repo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LocalImagePreviewer
import com.lithub.android.core.designsystem.component.MediaPreviewRequest
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenScrollChromeState
import com.lithub.android.core.designsystem.component.ZoomableImageCanvas
import com.lithub.android.core.designsystem.component.isImageFilePath
import com.lithub.android.core.designsystem.component.isMarkdownFilePath
import com.lithub.android.core.designsystem.component.isSvgFilePath
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.rememberMarkdownAnchorNavigator
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.GitHubUrlBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.lithub.android.core.designsystem.R as DesignSystemR

private const val ZOOM_PERCENT_MULTIPLIER = 100
private const val ZOOM_RESET_THRESHOLD = 1.02f
private const val INLINE_MARKDOWN_MAX_LINES = 200

@Composable
internal fun CodeFileViewer(
    codeFile: CodeFile,
    owner: String,
    repoName: String,
    branch: String,
    wrapLines: Boolean,
    showSource: Boolean,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    modifier: Modifier = Modifier,
    targetStartLine: Int? = null,
    targetEndLine: Int? = null,
    targetLineRequestId: Int = 0,
    onCopyLink: (permalink: String, rangeLabel: String) -> Unit = { _, _ -> },
    onCopyLines: (content: String, lineCount: Int) -> Unit = { _, _ -> },
    blameState: BlameUiState = BlameUiState(),
    onOpenCommit: (String) -> Unit = {},
    onOpenPriorBlame: (String) -> Unit = {},
    onStepBackPriorBlame: () -> Unit = {},
    onReturnToBaseBlame: () -> Unit = {},
    onRetryBlame: () -> Unit = {},
    scrollChromeState: ZenScrollChromeState? = null,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isImageFile = remember(codeFile.path) { isImageFilePath(codeFile.path) }
    val isSvgFile = remember(codeFile.path) { isSvgFilePath(codeFile.path) }
    val isMarkdownFile = remember(codeFile.path) { isMarkdownFilePath(codeFile.path) }
    when {
        isImageFile && (!isSvgFile || !showSource) ->
            CodeImageViewer(
                codeFile,
                owner,
                repoName,
                branch,
                navBarBottom,
                onOpenInBrowser,
                modifier,
                scrollChromeState,
            )
        isMarkdownFile && !showSource && codeFile.lines.isNotEmpty() ->
            CodeMarkdownViewer(
                codeFile,
                owner,
                repoName,
                branch,
                navBarBottom,
                onOpenUrl,
                onUserClick,
                modifier,
                scrollChromeState,
            )
        codeFile.lines.isEmpty() -> CodeEmptyFileView(codeFile.path, modifier, scrollChromeState)
        else ->
            CodeSourceViewer(
                codeFile = codeFile,
                owner = owner,
                repoName = repoName,
                branch = branch,
                wrapLines = wrapLines,
                targetStartLine = targetStartLine,
                targetEndLine = targetEndLine,
                targetLineRequestId = targetLineRequestId,
                navBarBottom = navBarBottom,
                onCopyLink = onCopyLink,
                onCopyLines = onCopyLines,
                onOpenUrl = onOpenUrl,
                blameState = blameState,
                onOpenCommit = onOpenCommit,
                onOpenPriorBlame = onOpenPriorBlame,
                onStepBackPriorBlame = onStepBackPriorBlame,
                onReturnToBaseBlame = onReturnToBaseBlame,
                onRetryBlame = onRetryBlame,
                modifier = modifier,
                scrollChromeState = scrollChromeState,
            )
    }
}

@Composable
private fun PinZenChromeVisible(
    scrollChromeState: ZenScrollChromeState?,
    key: String,
) {
    if (scrollChromeState != null) {
        LaunchedEffect(scrollChromeState, key) {
            scrollChromeState.canScroll = false
            scrollChromeState.show()
        }
    }
}

@Composable
private fun resolveImageViewerColors(
    useLightBackdrop: Boolean,
    isDark: Boolean,
): Pair<Color, Color> {
    val extended = LitHubTheme.extendedColors
    val backdropColor =
        when {
            useLightBackdrop && !isDark -> extended.codeWell
            !useLightBackdrop && isDark -> MaterialTheme.colorScheme.background
            else -> MaterialTheme.colorScheme.inverseSurface
        }
    val contentColor =
        when {
            useLightBackdrop && !isDark -> MaterialTheme.colorScheme.onSurface
            !useLightBackdrop && isDark -> MaterialTheme.colorScheme.onBackground
            else -> MaterialTheme.colorScheme.inverseOnSurface
        }
    return backdropColor to contentColor
}

@Composable
private fun CodeImageViewer(
    codeFile: CodeFile,
    owner: String,
    repoName: String,
    branch: String,
    navBarBottom: Dp,
    onOpenInBrowser: (String) -> Unit,
    modifier: Modifier = Modifier,
    scrollChromeState: ZenScrollChromeState? = null,
) {
    PinZenChromeVisible(scrollChromeState, codeFile.path)
    val isDark = LitHubTheme.extendedColors.isDark
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val rawUrl =
        remember(codeFile.rawUrl, owner, repoName, branch, codeFile.path, webBaseUrl) {
            codeFile.rawUrl?.takeIf { it.isNotBlank() }
                ?: (
                    GitHubUrlBuilder.rawBaseUrl(owner, repoName, branch, webBaseUrl = webBaseUrl) +
                        codeFile.path.trimStart('/')
                )
        }
    val blobUrl =
        remember(owner, repoName, branch, codeFile.path, webBaseUrl) {
            GitHubUrlBuilder.blobUrl(owner, repoName, branch, codeFile.path, webBaseUrl = webBaseUrl)
        }
    val imagePreviewer = LocalImagePreviewer.current
    var useLightBackdrop by remember(codeFile.path) { mutableStateOf(!isDark) }
    var currentScale by remember(codeFile.path) { mutableFloatStateOf(1f) }
    var resetSignal by remember(codeFile.path) { mutableIntStateOf(0) }
    val (backdropColor, contentColor) = resolveImageViewerColors(useLightBackdrop, isDark)
    val fileTitle = codeFile.path.substringAfterLast('/')
    val openPreview: () -> Unit = {
        imagePreviewer?.invoke(MediaPreviewRequest(imageUrl = rawUrl, title = fileTitle, sourceUrl = blobUrl))
    }

    Box(modifier = modifier.fillMaxSize().background(backdropColor).padding(bottom = navBarBottom)) {
        ZoomableImageCanvas(
            imageUrl = rawUrl,
            contentDescription = fileTitle,
            applySvgDarkModeAdaptation = !useLightBackdrop,
            contentColor = contentColor,
            resetSignal = resetSignal,
            onTap = { openPreview() },
            onScaleChanged = { currentScale = it },
            onOpenExternal = { onOpenInBrowser(blobUrl) },
            modifier = Modifier.fillMaxSize(),
        )
        CodeImageOverlayControls(
            useLightBackdrop = useLightBackdrop,
            currentScale = currentScale,
            canOpenFullscreen = imagePreviewer != null,
            onToggleBackdrop = { useLightBackdrop = !useLightBackdrop },
            onResetZoom = { resetSignal++ },
            onOpenFullscreen = { openPreview() },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
        )
    }
}

@Composable
private fun CodeImageOverlayControls(
    useLightBackdrop: Boolean,
    currentScale: Float,
    canOpenFullscreen: Boolean,
    onToggleBackdrop: () -> Unit,
    onResetZoom: () -> Unit,
    onOpenFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CodeImageOverlayPill(
            text =
                if (useLightBackdrop) {
                    stringResource(DesignSystemR.string.designsystem_image_backdrop_light)
                } else {
                    stringResource(DesignSystemR.string.designsystem_image_backdrop_dark)
                },
            onClick = onToggleBackdrop,
        )
        if (currentScale > ZOOM_RESET_THRESHOLD) {
            CodeImageOverlayPill(
                text =
                    stringResource(
                        R.string.repo_code_zoom_reset,
                        (currentScale * ZOOM_PERCENT_MULTIPLIER).toInt(),
                    ),
                onClick = onResetZoom,
                tabularNumbers = true,
            )
        } else if (canOpenFullscreen) {
            CodeImageOverlayPill(
                text = stringResource(R.string.repo_code_fullscreen),
                onClick = onOpenFullscreen,
            )
        }
    }
}

@Composable
private fun CodeImageOverlayPill(
    text: String,
    onClick: () -> Unit,
    tabularNumbers: Boolean = false,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(0.dp),
        color = Color.Black.copy(alpha = 0.68f),
    ) {
        Text(
            text = text,
            style =
                if (tabularNumbers) {
                    MaterialTheme.typography.labelMedium.tabularNumbers()
                } else {
                    MaterialTheme.typography.labelMedium
                },
            color = Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

private data class MarkdownViewerUrls(
    val webBaseUrl: String,
    val repoRootRawImageUrl: String,
    val repoRootWebUrl: String,
    val baseRawImageUrl: String,
    val baseWebUrl: String,
    val fileBlobUrl: String,
)

@Composable
private fun rememberMarkdownViewerUrls(
    owner: String,
    repoName: String,
    branch: String,
    path: String,
): MarkdownViewerUrls {
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    return remember(owner, repoName, branch, path, webBaseUrl) {
        val parentDir = path.substringBeforeLast('/', missingDelimiterValue = "")
        MarkdownViewerUrls(
            webBaseUrl = webBaseUrl,
            repoRootRawImageUrl = GitHubUrlBuilder.rawBaseUrl(owner, repoName, branch, webBaseUrl = webBaseUrl),
            repoRootWebUrl = GitHubUrlBuilder.blobBaseUrl(owner, repoName, branch, webBaseUrl = webBaseUrl),
            baseRawImageUrl = GitHubUrlBuilder.rawBaseUrl(owner, repoName, branch, parentDir, webBaseUrl = webBaseUrl),
            baseWebUrl = GitHubUrlBuilder.blobBaseUrl(owner, repoName, branch, parentDir, webBaseUrl = webBaseUrl),
            fileBlobUrl =
                GitHubUrlBuilder.blobUrl(
                    owner = owner,
                    repo = repoName,
                    ref = branch,
                    path = path.trimStart('/'),
                    webBaseUrl = webBaseUrl,
                ),
        )
    }
}

@Composable
private fun CodeMarkdownViewer(
    codeFile: CodeFile,
    owner: String,
    repoName: String,
    branch: String,
    navBarBottom: Dp,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    scrollChromeState: ZenScrollChromeState? = null,
) {
    val urls = rememberMarkdownViewerUrls(owner, repoName, branch, codeFile.path)
    val smallMarkdown =
        remember(codeFile.lines) {
            if (codeFile.lines.size <= INLINE_MARKDOWN_MAX_LINES) codeFile.lines.joinToString("\n") else null
        }
    val markdownText by produceState(
        initialValue = smallMarkdown.orEmpty(),
        codeFile.lines,
        smallMarkdown,
    ) {
        value = smallMarkdown ?: withContext(Dispatchers.Default) { codeFile.lines.joinToString("\n") }
    }
    val markdownBlocks =
        rememberParsedMarkdown(
            markdown = markdownText,
            baseRawImageUrl = urls.baseRawImageUrl,
            baseWebUrl = urls.baseWebUrl,
            repoRootRawImageUrl = urls.repoRootRawImageUrl,
            repoRootWebUrl = urls.repoRootWebUrl,
        )
    val detailsState = rememberMarkdownDetailsState(owner, repoName, branch, codeFile.path)
    val markdownListState = rememberLazyListState()
    if (scrollChromeState != null) {
        SyncZenChromeAtTop(listState = markdownListState, chromeState = scrollChromeState)
    }
    val onMarkdownAnchorClick =
        rememberMarkdownAnchorNavigator(
            listState = markdownListState,
            blocks = markdownBlocks,
            keyPrefix = "code_md",
            headerItemCount = { 0 },
            detailsState = detailsState,
        )
    LazyColumn(
        state = markdownListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp + navBarBottom),
    ) {
        litHubMarkdownItems(
            blocks = markdownBlocks,
            keyPrefix = "code_md",
            onLinkClick = onOpenUrl,
            onUserClick = onUserClick,
            onAnchorClick = onMarkdownAnchorClick,
            baseRawImageUrl = urls.baseRawImageUrl,
            baseWebUrl = urls.baseWebUrl,
            pageWebUrl = urls.fileBlobUrl,
            webBaseUrl = urls.webBaseUrl,
            contentPadding = PaddingValues(horizontal = 16.dp),
            detailsState = detailsState,
        )
    }
}

@Composable
private fun CodeEmptyFileView(
    filePath: String,
    modifier: Modifier = Modifier,
    scrollChromeState: ZenScrollChromeState? = null,
) {
    PinZenChromeVisible(scrollChromeState, filePath)
    val extended = LitHubTheme.extendedColors
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(extended.codeWell)
                .padding(16.dp),
    ) {
        LitHubEmptyState(
            title = stringResource(R.string.repo_code_empty_file_title),
            subtitle = stringResource(R.string.repo_code_empty_file_subtitle),
            icon = LitHubIcons.Description,
        )
    }
}
