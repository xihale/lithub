package com.lithub.android.feature.repo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.lithub.android.core.designsystem.component.ZoomableImageCanvas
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

private const val IMAGE_ZOOM_RESET_THRESHOLD = 1.02f
private const val IMAGE_ZOOM_PERCENT_MULTIPLIER = 100
private const val SMALL_MARKDOWN_INLINE_MAX_LINES = 200
private const val IMAGE_CONTROL_SCRIM_ALPHA = 0.68f

private data class CodeImageUrls(
    val rawUrl: String,
    val blobUrl: String,
)

private data class CodeMarkdownUrls(
    val repoRootRawImageUrl: String,
    val repoRootWebUrl: String,
    val baseRawImageUrl: String,
    val baseWebUrl: String,
    val fileBlobUrl: String,
)

@Composable
private fun rememberImageFileUrls(
    codeFile: CodeFile,
    owner: String,
    repoName: String,
    branch: String,
): CodeImageUrls {
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    return remember(codeFile.rawUrl, owner, repoName, branch, codeFile.path, webBaseUrl) {
        val rawUrl =
            codeFile.rawUrl?.takeIf { it.isNotBlank() }
                ?: (
                    GitHubUrlBuilder.rawBaseUrl(owner, repoName, branch, webBaseUrl = webBaseUrl) +
                        codeFile.path.trimStart('/')
                )
        val blobUrl = GitHubUrlBuilder.blobUrl(owner, repoName, branch, codeFile.path, webBaseUrl = webBaseUrl)
        CodeImageUrls(rawUrl = rawUrl, blobUrl = blobUrl)
    }
}

@Composable
internal fun CodeImageFileViewer(
    codeFile: CodeFile,
    owner: String,
    repoName: String,
    branch: String,
    isDark: Boolean,
    navBarBottom: Dp,
    onOpenInBrowser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val urls = rememberImageFileUrls(codeFile, owner, repoName, branch)
    val imagePreviewer = LocalImagePreviewer.current
    var useLightBackdrop by remember(codeFile.path) { mutableStateOf(!isDark) }
    var currentScale by remember(codeFile.path) { mutableFloatStateOf(1f) }
    var resetSignal by remember(codeFile.path) { mutableIntStateOf(0) }
    val backdropColor = resolveImageBackdropColor(useLightBackdrop, isDark, LitHubTheme.extendedColors.codeWell)
    val contentColor = resolveImageContentColor(useLightBackdrop, isDark)
    val fileTitle = codeFile.path.substringAfterLast('/')
    val openPreview = {
        imagePreviewer?.invoke(MediaPreviewRequest(urls.rawUrl, fileTitle, urls.blobUrl))
        Unit
    }

    Box(
        modifier = modifier.fillMaxSize().background(backdropColor).padding(bottom = navBarBottom),
    ) {
        ZoomableImageCanvas(
            imageUrl = urls.rawUrl,
            contentDescription = fileTitle,
            applySvgDarkModeAdaptation = !useLightBackdrop,
            contentColor = contentColor,
            resetSignal = resetSignal,
            onTap = openPreview,
            onScaleChanged = { currentScale = it },
            onOpenExternal = { onOpenInBrowser(urls.blobUrl) },
            modifier = Modifier.fillMaxSize(),
        )
        CodeImageControlOverlay(
            useLightBackdrop = useLightBackdrop,
            currentScale = currentScale,
            canOpenFullscreen = imagePreviewer != null,
            onToggleBackdrop = { useLightBackdrop = !useLightBackdrop },
            onResetZoom = { resetSignal++ },
            onOpenFullscreen = openPreview,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
        )
    }
}

@Composable
private fun resolveImageBackdropColor(
    useLightBackdrop: Boolean,
    isDark: Boolean,
    codeWellColor: Color,
): Color =
    when {
        useLightBackdrop && !isDark -> codeWellColor
        useLightBackdrop && isDark -> MaterialTheme.colorScheme.inverseSurface
        !useLightBackdrop && isDark -> MaterialTheme.colorScheme.background
        else -> MaterialTheme.colorScheme.inverseSurface
    }

@Composable
private fun resolveImageContentColor(
    useLightBackdrop: Boolean,
    isDark: Boolean,
): Color =
    when {
        useLightBackdrop && !isDark -> MaterialTheme.colorScheme.onSurface
        useLightBackdrop && isDark -> MaterialTheme.colorScheme.inverseOnSurface
        !useLightBackdrop && isDark -> MaterialTheme.colorScheme.onBackground
        else -> MaterialTheme.colorScheme.inverseOnSurface
    }

@Composable
private fun CodeImageControlOverlay(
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
        CodeImageOverlayButton(
            text =
                stringResource(
                    if (useLightBackdrop) {
                        DesignSystemR.string.designsystem_image_backdrop_light
                    } else {
                        DesignSystemR.string.designsystem_image_backdrop_dark
                    },
                ),
            onClick = onToggleBackdrop,
        )
        if (currentScale > IMAGE_ZOOM_RESET_THRESHOLD) {
            CodeImageOverlayButton(
                text =
                    stringResource(
                        R.string.repo_code_zoom_reset,
                        (currentScale * IMAGE_ZOOM_PERCENT_MULTIPLIER).toInt(),
                    ),
                tabular = true,
                onClick = onResetZoom,
            )
        } else if (canOpenFullscreen) {
            CodeImageOverlayButton(
                text = stringResource(R.string.repo_code_fullscreen),
                onClick = onOpenFullscreen,
            )
        }
    }
}

@Composable
private fun CodeImageOverlayButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tabular: Boolean = false,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(0.dp),
        color = Color.Black.copy(alpha = IMAGE_CONTROL_SCRIM_ALPHA),
        modifier = modifier,
    ) {
        Text(
            text = text,
            style =
                if (tabular) {
                    MaterialTheme.typography.labelMedium.tabularNumbers()
                } else {
                    MaterialTheme.typography.labelMedium
                },
            color = Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun rememberMarkdownFileUrls(
    owner: String,
    repoName: String,
    branch: String,
    path: String,
    webBaseUrl: String,
): CodeMarkdownUrls =
    remember(owner, repoName, branch, path, webBaseUrl) {
        val parentDir = path.substringBeforeLast('/', missingDelimiterValue = "")
        CodeMarkdownUrls(
            repoRootRawImageUrl = GitHubUrlBuilder.rawBaseUrl(owner, repoName, branch, webBaseUrl = webBaseUrl),
            repoRootWebUrl = GitHubUrlBuilder.blobBaseUrl(owner, repoName, branch, webBaseUrl = webBaseUrl),
            baseRawImageUrl = GitHubUrlBuilder.rawBaseUrl(owner, repoName, branch, parentDir, webBaseUrl = webBaseUrl),
            baseWebUrl = GitHubUrlBuilder.blobBaseUrl(owner, repoName, branch, parentDir, webBaseUrl = webBaseUrl),
            fileBlobUrl =
                GitHubUrlBuilder.blobUrl(
                    owner,
                    repoName,
                    branch,
                    path.trimStart('/'),
                    webBaseUrl = webBaseUrl,
                ),
        )
    }

@Composable
internal fun CodeMarkdownFileViewer(
    codeFile: CodeFile,
    owner: String,
    repoName: String,
    branch: String,
    navBarBottom: Dp,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val smallMarkdown =
        remember(codeFile.lines) {
            if (codeFile.lines.size <= SMALL_MARKDOWN_INLINE_MAX_LINES) codeFile.lines.joinToString("\n") else null
        }
    val markdownText by produceState(initialValue = smallMarkdown.orEmpty(), codeFile.lines, smallMarkdown) {
        value = smallMarkdown ?: withContext(Dispatchers.Default) { codeFile.lines.joinToString("\n") }
    }
    val urls = rememberMarkdownFileUrls(owner, repoName, branch, codeFile.path, webBaseUrl)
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
    val onAnchorClick =
        rememberMarkdownAnchorNavigator(markdownListState, markdownBlocks, "code_md", { 0 }, detailsState)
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
            onAnchorClick = onAnchorClick,
            baseRawImageUrl = urls.baseRawImageUrl,
            baseWebUrl = urls.baseWebUrl,
            pageWebUrl = urls.fileBlobUrl,
            webBaseUrl = webBaseUrl,
            contentPadding = PaddingValues(horizontal = 16.dp),
            detailsState = detailsState,
        )
    }
}

@Composable
internal fun CodeEmptyFileView(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(LitHubTheme.extendedColors.codeWell)
                .padding(16.dp),
    ) {
        LitHubEmptyState(
            title = stringResource(R.string.repo_code_empty_file_title),
            subtitle = stringResource(R.string.repo_code_empty_file_subtitle),
            icon = LitHubIcons.Description,
        )
    }
}
