package com.lithub.android.core.designsystem.component

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size as CoilSize
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.tabularNumbers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Request payload for the in-app fullscreen zoomable image/media previewer.
 */
@Immutable
data class MediaPreviewRequest(
    val imageUrl: String,
    val title: String? = null,
    val sourceUrl: String? = null,
    val applySvgDarkModeAdaptation: Boolean = true,
)

/**
 * App-wide CompositionLocal for opening an image/media resource in the fullscreen zoomable viewer.
 */
val LocalImagePreviewer = staticCompositionLocalOf<((MediaPreviewRequest) -> Unit)?> { null }

private val IMAGE_FILE_EXTENSIONS = setOf(
    "png", "jpg", "jpeg", "webp", "gif", "svg", "bmp", "ico", "avif", "heic", "heif",
)

private val MARKDOWN_FILE_EXTENSIONS = setOf(
    "md", "markdown", "mdown", "mkd",
)

private val KNOWN_IMAGE_HOSTS = setOf(
    "avatars.githubusercontent.com",
    "camo.githubusercontent.com",
    "user-images.githubusercontent.com",
    "private-user-images.githubusercontent.com",
    "repository-images.githubusercontent.com",
    "opengraph.githubassets.com",
)

private val GITHUB_BLOB_URL_REGEX = Regex(
    """^https?://(?:www\.)?github\.com/([^/?#]+)/([^/?#]+)/blob/([^/?#]+)/(.+?)(?:\?[^#]*)?(?:#.*)?$""",
    RegexOption.IGNORE_CASE,
)

private val AVATAR_SIZE_PARAM_REGEX = Regex("""([?&])(size|s)=\d+""", RegexOption.IGNORE_CASE)

/**
 * Returns true if [path] has a supported image file extension.
 */
fun isImageFilePath(path: String): Boolean {
    val clean = path.substringBefore('?').substringBefore('#').trim()
    val ext = clean.substringAfterLast('.', missingDelimiterValue = "").lowercase()
    return ext in IMAGE_FILE_EXTENSIONS
}

/**
 * Returns true if [path] is an SVG image file.
 */
fun isSvgFilePath(path: String): Boolean {
    val clean = path.substringBefore('?').substringBefore('#').trim()
    return clean.substringAfterLast('.', missingDelimiterValue = "").equals("svg", ignoreCase = true)
}

/**
 * Returns true if [path] is a Markdown document file.
 */
fun isMarkdownFilePath(path: String): Boolean {
    val clean = path.substringBefore('?').substringBefore('#').trim()
    val ext = clean.substringAfterLast('.', missingDelimiterValue = "").lowercase()
    return ext in MARKDOWN_FILE_EXTENSIONS
}

/**
 * Returns true if [url] points directly to a raster/SVG image resource (by path extension
 * or known GitHub image-only CDN host).
 */
fun isLikelyImageUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (!trimmed.startsWith("https://", ignoreCase = true) &&
        !trimmed.startsWith("http://", ignoreCase = true)
    ) {
        return false
    }
    val withoutScheme = trimmed.substringAfter("://")
    val host = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#').lowercase()
    val path = withoutScheme.substringAfter('/', missingDelimiterValue = "")
        .substringBefore('?')
        .substringBefore('#')
    if (isImageFilePath(path)) return true
    if (host in KNOWN_IMAGE_HOSTS) return true
    return false
}

/**
 * If [url] is a GitHub `blob` URL pointing to an image file, returns the corresponding
 * `raw.githubusercontent.com` URL so it can be loaded directly by Coil.
 */
fun resolveGitHubBlobToRawImageUrl(url: String): String? {
    val match = GITHUB_BLOB_URL_REGEX.matchEntire(url.trim()) ?: return null
    val owner = match.groupValues[1]
    val repo = match.groupValues[2]
    val ref = match.groupValues[3]
    val path = match.groupValues[4]
    if (!isImageFilePath(path)) return null
    return "https://raw.githubusercontent.com/$owner/$repo/$ref/$path"
}

/**
 * Extracts a clean display title (filename) from an image URL when no explicit alt text is present.
 */
fun extractMediaTitleFromUrl(url: String): String? {
    val path = url.trim()
        .substringBefore('?')
        .substringBefore('#')
        .trimEnd('/')
    val segment = path.substringAfterLast('/', missingDelimiterValue = "").trim()
    if (segment.isEmpty() || segment.contains("://")) return null
    return runCatching { java.net.URLDecoder.decode(segment, "UTF-8") }
        .getOrDefault(segment)
        .takeIf { it.isNotBlank() }
}

/**
 * Upgrades small GitHub avatar URLs (e.g., `?size=128` or `&s=64`) to a crisp higher resolution
 * for fullscreen inspection.
 */
fun upgradeAvatarUrlForPreview(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return trimmed
    return if (AVATAR_SIZE_PARAM_REGEX.containsMatchIn(trimmed)) {
        AVATAR_SIZE_PARAM_REGEX.replace(trimmed, "$1$2=512")
    } else {
        trimmed
    }
}

private enum class ViewerBackdrop(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
}

private const val MIN_ZOOM_SCALE = 1f
private const val MAX_ZOOM_SCALE = 8f
private const val DOUBLE_TAP_ZOOM_SCALE = 2.5f

private fun clampPanOffset(offset: Offset, scale: Float, containerSize: IntSize): Offset {
    if (scale <= 1f || containerSize.width <= 0 || containerSize.height <= 0) {
        return Offset.Zero
    }
    val maxX = (containerSize.width * (scale - 1f)) / 2f
    val maxY = (containerSize.height * (scale - 1f)) / 2f
    return Offset(
        x = offset.x.coerceIn(-maxX, maxX),
        y = offset.y.coerceIn(-maxY, maxY),
    )
}

/**
 * Fullscreen immersive image/media viewer dialog with pinch-to-zoom, double-tap zoom,
 * free 2D pan, swipe-down to dismiss, light/dark backdrop toggle, copy/share/open actions.
 */
@Composable
fun LitHubImageViewerDialog(
    request: MediaPreviewRequest,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val uriHandler = LocalUriHandler.current

    var showChrome by remember { mutableStateOf(true) }
    var copiedLink by remember { mutableStateOf(false) }
    var backdrop by remember { mutableStateOf(ViewerBackdrop.DARK) }
    var dismissProgress by remember { mutableFloatStateOf(0f) }
    var currentScale by remember { mutableFloatStateOf(1f) }
    var resetSignal by remember { mutableIntStateOf(0) }

    LaunchedEffect(copiedLink) {
        if (copiedLink) {
            delay(1500)
            copiedLink = false
        }
    }

    val displayTitle = remember(request.title, request.imageUrl) {
        request.title?.trim()?.takeIf { it.isNotEmpty() }
            ?: extractMediaTitleFromUrl(request.imageUrl)
            ?: "Image preview"
    }
    val openableUrl = request.sourceUrl?.takeIf { it.isNotBlank() } ?: request.imageUrl
    val hasDistinctSourceLink = !request.sourceUrl.isNullOrBlank() &&
        request.sourceUrl != request.imageUrl

    val baseBgColor = when (backdrop) {
        ViewerBackdrop.DARK -> Color(0xFF0A0C10)
        ViewerBackdrop.LIGHT -> Color(0xFFF6F8FA)
    }
    val scrimAlpha = (1f - dismissProgress * 0.75f).coerceIn(0.2f, 1f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(baseBgColor.copy(alpha = scrimAlpha)),
        ) {
            ZoomableImageCanvas(
                imageUrl = request.imageUrl,
                contentDescription = displayTitle,
                applySvgDarkModeAdaptation = request.applySvgDarkModeAdaptation && backdrop == ViewerBackdrop.DARK,
                contentColor = if (backdrop == ViewerBackdrop.DARK) Color.White else Color(0xFF1F2328),
                resetSignal = resetSignal,
                onTap = { showChrome = !showChrome },
                onDismiss = onDismiss,
                onDismissProgressChanged = { dismissProgress = it },
                onScaleChanged = { currentScale = it },
                onOpenExternal = {
                    if (externalUrlOpener != null) {
                        externalUrlOpener(openableUrl)
                    } else {
                        runCatching { uriHandler.openUri(openableUrl) }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Top translucent chrome bar
            AnimatedVisibility(
                visible = showChrome && dismissProgress < 0.05f,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.62f))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = LitHubIcons.Close,
                            contentDescription = "Close preview",
                            tint = Color.White,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (hasDistinctSourceLink) {
                            Text(
                                text = request.sourceUrl.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Light / Dark backdrop toggle (helpful for transparent PNGs & SVGs)
                    Surface(
                        onClick = {
                            backdrop = if (backdrop == ViewerBackdrop.DARK) {
                                ViewerBackdrop.LIGHT
                            } else {
                                ViewerBackdrop.DARK
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = backdrop.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Image URL", openableUrl))
                            copiedLink = true
                        },
                    ) {
                        Icon(
                            imageVector = if (copiedLink) LitHubIcons.Check else LitHubIcons.ContentCopy,
                            contentDescription = "Copy link",
                            tint = if (copiedLink) Color(0xFF56D364) else Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, openableUrl)
                                putExtra(Intent.EXTRA_SUBJECT, displayTitle)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, "Share link"))
                            }
                        },
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Share,
                            contentDescription = "Share link",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            if (externalUrlOpener != null) {
                                externalUrlOpener(openableUrl)
                            } else {
                                runCatching { uriHandler.openUri(openableUrl) }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = LitHubIcons.OpenInNew,
                            contentDescription = "Open in browser",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Bottom zoom indicator & reset pill (shown when zoomed in)
            AnimatedVisibility(
                visible = showChrome && currentScale > 1.02f && dismissProgress < 0.05f,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
            ) {
                Surface(
                    onClick = { resetSignal++ },
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.7f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${(currentScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                            color = Color.White,
                        )
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF79B8FF),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable interactive zoomable & pannable image canvas powered by Coil 3.
 *
 * Supports:
 * - Pinch-to-zoom (1x..8x) anchored around the gesture centroid
 * - Free 2D pan when zoomed in, clamped to container bounds
 * - Double-tap to smoothly zoom to 2.5x at the tap point (or reset to 1x)
 * - Optional swipe-down to dismiss when [onDismiss] is provided and scale == 1x
 */
@Composable
fun ZoomableImageCanvas(
    imageUrl: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    applySvgDarkModeAdaptation: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    resetSignal: Int = 0,
    onTap: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    onDismissProgressChanged: ((Float) -> Unit)? = null,
    onScaleChanged: ((Float) -> Unit)? = null,
    onOpenExternal: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val svgAdaptationMode = LocalSvgAdaptationMode.current
    val scope = rememberCoroutineScope()

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var retryKey by remember(imageUrl) { mutableIntStateOf(0) }

    val scaleAnim = remember(imageUrl) { Animatable(MIN_ZOOM_SCALE) }
    val offsetAnim = remember(imageUrl) { Animatable(Offset.Zero, Offset.VectorConverter) }
    val dismissOffsetYAnim = remember(imageUrl) { Animatable(0f) }

    val dismissThresholdPx = with(density) { 140.dp.toPx() }
    val touchSlopPx = with(density) { 8.dp.toPx() }

    LaunchedEffect(resetSignal) {
        if (resetSignal > 0) {
            launch {
                scaleAnim.animateTo(
                    MIN_ZOOM_SCALE,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                )
            }
            launch {
                offsetAnim.animateTo(
                    Offset.Zero,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                )
            }
        }
    }

    LaunchedEffect(scaleAnim.value) {
        onScaleChanged?.invoke(scaleAnim.value)
    }

    LaunchedEffect(dismissOffsetYAnim.value) {
        if (onDismiss != null) {
            val progress = (abs(dismissOffsetYAnim.value) / (dismissThresholdPx * 1.6f)).coerceIn(0f, 1f)
            onDismissProgressChanged?.invoke(progress)
        }
    }

    val request = remember(imageUrl, retryKey, context, applySvgDarkModeAdaptation, svgAdaptationMode) {
        ImageRequest.Builder(context)
            .data(imageUrl)
            .size(CoilSize.ORIGINAL)
            .svgDarkModeAdaptation(
                isDarkTheme = applySvgDarkModeAdaptation,
                mode = svgAdaptationMode,
            )
            .crossfade(180)
            .build()
    }

    Box(
        modifier = modifier
            .onSizeChanged { containerSize = it }
            .pointerInput(imageUrl, containerSize) {
                detectTapGestures(
                    onTap = { onTap?.invoke() },
                    onDoubleTap = { tapOffset ->
                        scope.launch {
                            val current = scaleAnim.value
                            if (current > 1.05f) {
                                launch {
                                    scaleAnim.animateTo(
                                        MIN_ZOOM_SCALE,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                                launch {
                                    offsetAnim.animateTo(
                                        Offset.Zero,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            } else {
                                val targetScale = DOUBLE_TAP_ZOOM_SCALE
                                val center = Offset(
                                    containerSize.width / 2f,
                                    containerSize.height / 2f,
                                )
                                val centroidFromCenter = tapOffset - center
                                val rawTargetOffset = -centroidFromCenter * (targetScale - 1f)
                                val clamped = clampPanOffset(rawTargetOffset, targetScale, containerSize)
                                launch {
                                    scaleAnim.animateTo(
                                        targetScale,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                                launch {
                                    offsetAnim.animateTo(
                                        clamped,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            }
                        }
                    },
                )
            }
            .pointerInput(imageUrl, containerSize, onDismiss) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var isDraggingToDismiss = false
                    var accumulatedDismissY = 0f
                    var totalDragDistance = 0f

                    do {
                        val event = awaitPointerEvent()
                        val canceled = event.changes.any { it.isConsumed }
                        if (canceled) break

                        val pressedCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = true)

                        val currentScale = scaleAnim.value
                        val isPinching = pressedCount >= 2 && zoomChange != 1f

                        if (isPinching || currentScale > 1.01f) {
                            // Reset any partial dismiss drag when zooming
                            if (isDraggingToDismiss) {
                                isDraggingToDismiss = false
                                scope.launch { dismissOffsetYAnim.snapTo(0f) }
                            }

                            val newScale = (currentScale * zoomChange).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
                            val scaleRatio = if (currentScale > 0f) newScale / currentScale else 1f
                            val center = Offset(
                                containerSize.width / 2f,
                                containerSize.height / 2f,
                            )
                            val centroidFromCenter = if (centroid != Offset.Unspecified) {
                                centroid - center
                            } else {
                                Offset.Zero
                            }
                            val rawOffset = (offsetAnim.value - centroidFromCenter) * scaleRatio +
                                centroidFromCenter + panChange
                            val clampedOffset = clampPanOffset(rawOffset, newScale, containerSize)

                            scope.launch {
                                scaleAnim.snapTo(newScale)
                                offsetAnim.snapTo(clampedOffset)
                            }

                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        } else if (onDismiss != null && pressedCount == 1 && panChange != Offset.Zero) {
                            totalDragDistance += panChange.getDistance()
                            if (!isDraggingToDismiss && totalDragDistance > touchSlopPx) {
                                if (abs(panChange.y) > abs(panChange.x) * 1.15f) {
                                    isDraggingToDismiss = true
                                }
                            }
                            if (isDraggingToDismiss) {
                                accumulatedDismissY += panChange.y
                                scope.launch { dismissOffsetYAnim.snapTo(accumulatedDismissY) }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (isDraggingToDismiss) {
                        if (abs(accumulatedDismissY) >= dismissThresholdPx) {
                            onDismiss?.invoke()
                        } else {
                            scope.launch {
                                dismissOffsetYAnim.animateTo(
                                    0f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        SubcomposeAsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    translationX = offsetAnim.value.x
                    translationY = offsetAnim.value.y + dismissOffsetYAnim.value
                },
            loading = {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 2.5.dp,
                    )
                }
            },
            error = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.widthIn(max = 280.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.ErrorOutline,
                            contentDescription = null,
                            tint = contentColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "Couldn't load image",
                            style = MaterialTheme.typography.titleSmall,
                            color = contentColor,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalButton(
                                onClick = { retryKey++ },
                                shape = LitHubControlShape,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Retry")
                            }
                            if (onOpenExternal != null) {
                                TextButton(onClick = onOpenExternal) {
                                    Text("Open in browser")
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}
