package com.lithub.android.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.rememberSplineBasedDecay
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.AmoledBlack
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalZenStatusBarHidden
import com.lithub.android.core.designsystem.theme.ThingsDarkCanvas
import com.lithub.android.core.designsystem.theme.ThingsLightCodeWell
import com.lithub.android.core.designsystem.theme.ThingsLightPrimaryInk
import com.lithub.android.core.designsystem.theme.tabularNumbers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import coil3.size.Size as CoilSize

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

private val IMAGE_FILE_EXTENSIONS =
    setOf(
        "png",
        "jpg",
        "jpeg",
        "webp",
        "gif",
        "svg",
        "bmp",
        "ico",
        "avif",
        "heic",
        "heif",
    )

private val MARKDOWN_FILE_EXTENSIONS =
    setOf(
        "md",
        "markdown",
        "mdown",
        "mkd",
    )

private val KNOWN_IMAGE_HOSTS =
    setOf(
        "avatars.githubusercontent.com",
        "camo.githubusercontent.com",
        "user-images.githubusercontent.com",
        "private-user-images.githubusercontent.com",
        "repository-images.githubusercontent.com",
        "opengraph.githubassets.com",
    )

private val GITHUB_BLOB_URL_REGEX =
    Regex(
        """^https?://([^/?#]+)/([^/?#]+)/([^/?#]+)/blob/([^/?#]+)/(.+?)(?:\?[^#]*)?(?:#.*)?$""",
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
    val host =
        withoutScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .lowercase()
    val path =
        withoutScheme
            .substringAfter('/', missingDelimiterValue = "")
            .substringBefore('?')
            .substringBefore('#')
    if (isImageFilePath(path)) return true
    if (host in KNOWN_IMAGE_HOSTS) return true
    return false
}

private const val BLOB_GROUP_AUTHORITY = 1
private const val BLOB_GROUP_OWNER = 2
private const val BLOB_GROUP_REPO = 3
private const val BLOB_GROUP_REF = 4
private const val BLOB_GROUP_PATH = 5

/**
 * If [url] is a GitHub or configured GHES `blob` URL pointing to an image file, returns the
 * corresponding raw image URL (`raw.githubusercontent.com` for `github.com`, or
 * `<webBaseUrl>/<owner>/<repo>/raw/<ref>/<path>` for GHES) so it can be loaded directly by Coil.
 */
fun resolveGitHubBlobToRawImageUrl(
    url: String,
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String? {
    val match = GITHUB_BLOB_URL_REGEX.matchEntire(url.trim()) ?: return null
    val groups = match.groupValues
    val authority = groups[BLOB_GROUP_AUTHORITY].lowercase()
    val owner = groups[BLOB_GROUP_OWNER]
    val repo = groups[BLOB_GROUP_REPO]
    val ref = groups[BLOB_GROUP_REF]
    val path = groups[BLOB_GROUP_PATH]
    return when {
        !isImageFilePath(path) -> null
        authority == "github.com" || authority == "www.github.com" ->
            "https://raw.githubusercontent.com/$owner/$repo/$ref/$path"
        else -> {
            val normalizedBase =
                com.lithub.android.core.model.GitHubUrlBuilder
                    .normalizeWebBaseUrl(webBaseUrl)
            val configuredAuthority = normalizedBase.substringAfter("://").substringBefore('/').lowercase()
            if (authority == configuredAuthority) {
                "$normalizedBase/$owner/$repo/raw/$ref/$path"
            } else {
                null
            }
        }
    }
}

/**
 * Extracts a clean display title (filename) from an image URL when no explicit alt text is present.
 */
fun extractMediaTitleFromUrl(url: String): String? {
    val path =
        url
            .trim()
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

private enum class ViewerBackdrop(
    @param:androidx.annotation.StringRes val labelRes: Int,
) {
    DARK(R.string.designsystem_image_backdrop_dark),
    LIGHT(R.string.designsystem_image_backdrop_light),
}

private const val MIN_ZOOM_SCALE = 1f
private const val MAX_ZOOM_SCALE = 8f
private const val DOUBLE_TAP_ZOOM_SCALE = 2.5f

internal fun computePanBounds(
    scale: Float,
    containerSize: IntSize,
): Offset {
    if (scale <= 1f || containerSize.width <= 0 || containerSize.height <= 0) {
        return Offset.Zero
    }
    return Offset(
        x = (containerSize.width * (scale - 1f)) / 2f,
        y = (containerSize.height * (scale - 1f)) / 2f,
    )
}

internal fun clampPanOffset(
    offset: Offset,
    scale: Float,
    containerSize: IntSize,
): Offset {
    val bounds = computePanBounds(scale, containerSize)
    if (bounds == Offset.Zero) {
        return Offset.Zero
    }
    return Offset(
        x = offset.x.coerceIn(-bounds.x, bounds.x),
        y = offset.y.coerceIn(-bounds.y, bounds.y),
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

    val fallbackPreviewTitle = stringResource(R.string.designsystem_image_preview_title)
    val displayTitle =
        remember(request.title, request.imageUrl, fallbackPreviewTitle) {
            request.title?.trim()?.takeIf { it.isNotEmpty() }
                ?: extractMediaTitleFromUrl(request.imageUrl)
                ?: fallbackPreviewTitle
        }
    val openableUrl = request.sourceUrl?.takeIf { it.isNotBlank() } ?: request.imageUrl
    val hasDistinctSourceLink =
        !request.sourceUrl.isNullOrBlank() &&
            request.sourceUrl != request.imageUrl

    val extended = LitHubTheme.extendedColors
    val isPureBlack = LitHubTheme.isPureBlack
    val baseBgColor =
        when (backdrop) {
            ViewerBackdrop.DARK -> if (isPureBlack) AmoledBlack else ThingsDarkCanvas
            ViewerBackdrop.LIGHT -> ThingsLightCodeWell
        }
    val scrimAlpha = (1f - dismissProgress * 0.75f).coerceIn(0.2f, 1f)

    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
            ),
    ) {
        SyncOverlayZenStatusBar()
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(
                        if (LocalZenStatusBarHidden.current) {
                            Modifier.consumeWindowInsets(
                                WindowInsets.statusBars.only(WindowInsetsSides.Top),
                            )
                        } else {
                            Modifier
                        },
                    ).background(baseBgColor.copy(alpha = scrimAlpha)),
        ) {
            ZoomableImageCanvas(
                imageUrl = request.imageUrl,
                contentDescription = displayTitle,
                applySvgDarkModeAdaptation = request.applySvgDarkModeAdaptation && backdrop == ViewerBackdrop.DARK,
                contentColor = if (backdrop == ViewerBackdrop.DARK) Color.White else ThingsLightPrimaryInk,
                resetSignal = resetSignal,
                onTap = { showChrome = !showChrome },
                onDismiss = onDismiss,
                onDismissProgressChanged = { dismissProgress = it },
                onScaleChanged = { currentScale = it },
                onOpenExternal = {
                    if (externalUrlOpener != null) {
                        externalUrlOpener(openableUrl)
                    } else {
                        runCatching { uriHandler.openUri(openableUrl) }.getOrElse { }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Top translucent chrome bar
            AnimatedVisibility(
                visible = showChrome && dismissProgress < 0.05f,
                enter = LitHubMotion.fadeEnter(),
                exit = LitHubMotion.fadeExit(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    modifier =
                        Modifier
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
                            contentDescription = stringResource(R.string.designsystem_image_close_preview),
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
                            backdrop =
                                if (backdrop == ViewerBackdrop.DARK) {
                                    ViewerBackdrop.LIGHT
                                } else {
                                    ViewerBackdrop.DARK
                                }
                        },
                        shape = RoundedCornerShape(0.dp),
                        color = Color.White.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = stringResource(backdrop.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }

                    val shareLinkLabel = stringResource(R.string.designsystem_image_share_link)
                    val haptics = rememberLitHubHaptics()
                    IconButton(
                        onClick = {
                            if (copyTextToClipboard(context, "Image URL", openableUrl).copied) {
                                copiedLink = true
                                haptics.confirm()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (copiedLink) LitHubIcons.Check else LitHubIcons.ContentCopy,
                            contentDescription = stringResource(R.string.designsystem_image_copy_link),
                            tint = if (copiedLink) extended.emerald else Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            shareTextUrl(
                                context = context,
                                url = openableUrl,
                                title = shareLinkLabel,
                                subject = displayTitle,
                            )
                        },
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Share,
                            contentDescription = shareLinkLabel,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            if (externalUrlOpener != null) {
                                externalUrlOpener(openableUrl)
                            } else {
                                runCatching { uriHandler.openUri(openableUrl) }.getOrElse { }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = LitHubIcons.OpenInNew,
                            contentDescription = stringResource(R.string.designsystem_image_open_in_browser),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Bottom zoom indicator & reset pill (shown when zoomed in)
            AnimatedVisibility(
                visible = showChrome && currentScale > 1.02f && dismissProgress < 0.05f,
                enter = LitHubMotion.fadeEnter(),
                exit = LitHubMotion.fadeExit(),
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 20.dp),
            ) {
                Surface(
                    onClick = { resetSignal++ },
                    shape = RoundedCornerShape(0.dp),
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
                            text = stringResource(R.string.designsystem_image_reset),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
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
    val touchSlopPx = LocalViewConfiguration.current.touchSlop
    val decay = rememberSplineBasedDecay<Offset>()
    var activeFlingJob by remember(imageUrl) { mutableStateOf<Job?>(null) }
    val reducedMotion = LitHubTheme.reducedMotion
    val zoomFloatSpec by rememberUpdatedState(
        LitHubMotion.specOrSnap<Float>(
            spec = spring(stiffness = Spring.StiffnessMediumLow),
            reducedMotion = reducedMotion,
        ),
    )
    val zoomOffsetSpec by rememberUpdatedState(
        LitHubMotion.specOrSnap<Offset>(
            spec = spring(stiffness = Spring.StiffnessMediumLow),
            reducedMotion = reducedMotion,
        ),
    )

    LaunchedEffect(resetSignal) {
        if (resetSignal > 0) {
            launch {
                scaleAnim.animateTo(
                    MIN_ZOOM_SCALE,
                    animationSpec = zoomFloatSpec,
                )
            }
            launch {
                offsetAnim.animateTo(
                    Offset.Zero,
                    animationSpec = zoomOffsetSpec,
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

    val request =
        remember(imageUrl, retryKey, context, applySvgDarkModeAdaptation, svgAdaptationMode, reducedMotion) {
            ImageRequest
                .Builder(context)
                .data(imageUrl)
                .size(CoilSize.ORIGINAL)
                .svgDarkModeAdaptation(
                    isDarkTheme = applySvgDarkModeAdaptation,
                    mode = svgAdaptationMode,
                ).apply {
                    if (reducedMotion) {
                        crossfade(false)
                    } else {
                        crossfade(180)
                    }
                }.build()
        }

    Box(
        modifier =
            modifier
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
                                            animationSpec = zoomFloatSpec,
                                        )
                                    }
                                    launch {
                                        offsetAnim.animateTo(
                                            Offset.Zero,
                                            animationSpec = zoomOffsetSpec,
                                        )
                                    }
                                } else {
                                    val targetScale = DOUBLE_TAP_ZOOM_SCALE
                                    val center =
                                        Offset(
                                            containerSize.width / 2f,
                                            containerSize.height / 2f,
                                        )
                                    val centroidFromCenter = tapOffset - center
                                    val rawTargetOffset = -centroidFromCenter * (targetScale - 1f)
                                    val clamped = clampPanOffset(rawTargetOffset, targetScale, containerSize)
                                    launch {
                                        scaleAnim.animateTo(
                                            targetScale,
                                            animationSpec = zoomFloatSpec,
                                        )
                                    }
                                    launch {
                                        offsetAnim.animateTo(
                                            clamped,
                                            animationSpec = zoomOffsetSpec,
                                        )
                                    }
                                }
                            }
                        },
                    )
                }.pointerInput(imageUrl, containerSize, onDismiss) {
                    val velocityTracker = VelocityTracker()
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        activeFlingJob?.cancel()
                        activeFlingJob = null
                        velocityTracker.resetTracking()

                        var gestureScale = scaleAnim.value
                        var gestureOffset = offsetAnim.value
                        var isDraggingToDismiss = false
                        var isDismissDirectionRejected = false
                        var accumulatedDismissY = 0f
                        var totalDrag = Offset.Zero
                        var didPanWhileZoomed = false
                        var lastWasPinching = false

                        do {
                            val event = awaitPointerEvent()
                            val canceled = event.changes.any { it.isConsumed }
                            if (canceled) break

                            val pressedChanges = event.changes.filter { it.pressed }
                            val pressedCount = pressedChanges.size
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)

                            val isPinching = pressedCount >= 2 && zoomChange != 1f

                            if (pressedCount >= 2) {
                                velocityTracker.resetTracking()
                                lastWasPinching = true
                            }

                            if (isPinching || gestureScale > 1.01f) {
                                // Reset any partial dismiss drag when zooming
                                if (isDraggingToDismiss) {
                                    isDraggingToDismiss = false
                                    accumulatedDismissY = 0f
                                    scope.launch { dismissOffsetYAnim.snapTo(0f) }
                                }

                                val newScale = (gestureScale * zoomChange).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
                                val scaleRatio = if (gestureScale > 0f) newScale / gestureScale else 1f
                                val center =
                                    Offset(
                                        containerSize.width / 2f,
                                        containerSize.height / 2f,
                                    )
                                val centroidFromCenter =
                                    if (centroid != Offset.Unspecified) {
                                        centroid - center
                                    } else {
                                        Offset.Zero
                                    }
                                val rawOffset =
                                    (gestureOffset - centroidFromCenter) * scaleRatio +
                                        centroidFromCenter + panChange
                                val clampedOffset = clampPanOffset(rawOffset, newScale, containerSize)

                                // Track locally in awaitEachGesture so subsequent pointer events
                                // never read stale Animatable values and drop pan deltas.
                                gestureScale = newScale
                                gestureOffset = clampedOffset
                                scope.launch {
                                    scaleAnim.snapTo(newScale)
                                    offsetAnim.snapTo(clampedOffset)
                                }

                                if (pressedCount == 1 && panChange != Offset.Zero) {
                                    val pointer = pressedChanges.first()
                                    velocityTracker.addPosition(pointer.uptimeMillis, pointer.position)
                                    didPanWhileZoomed = true
                                    lastWasPinching = false
                                }

                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            } else if (onDismiss != null && pressedCount == 1 && panChange != Offset.Zero) {
                                totalDrag += panChange
                                if (!isDraggingToDismiss &&
                                    !isDismissDirectionRejected &&
                                    totalDrag.getDistance() > touchSlopPx
                                ) {
                                    if (abs(totalDrag.y) > abs(totalDrag.x) * 1.25f) {
                                        isDraggingToDismiss = true
                                    } else {
                                        isDismissDirectionRejected = true
                                    }
                                }
                                if (isDraggingToDismiss) {
                                    accumulatedDismissY = totalDrag.y
                                    val targetDismissY = accumulatedDismissY
                                    scope.launch { dismissOffsetYAnim.snapTo(targetDismissY) }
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
                                        animationSpec = zoomFloatSpec,
                                    )
                                }
                            }
                        } else if (didPanWhileZoomed && !lastWasPinching && gestureScale > 1.01f) {
                            val velocity = velocityTracker.calculateVelocity()
                            val initialVelocity = Offset(velocity.x, velocity.y)
                            if (initialVelocity.getDistance() > 100f) {
                                val bounds = computePanBounds(gestureScale, containerSize)
                                activeFlingJob =
                                    scope.launch {
                                        offsetAnim.snapTo(gestureOffset)
                                        offsetAnim.updateBounds(
                                            lowerBound = Offset(-bounds.x, -bounds.y),
                                            upperBound = Offset(bounds.x, bounds.y),
                                        )
                                        try {
                                            offsetAnim.animateDecay(
                                                initialVelocity = initialVelocity,
                                                animationSpec = decay,
                                            )
                                        } finally {
                                            offsetAnim.updateBounds(lowerBound = null, upperBound = null)
                                        }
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
            modifier =
                Modifier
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
                    modifier =
                        Modifier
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
                            text = stringResource(R.string.designsystem_image_load_failed),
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
                                Text(stringResource(R.string.designsystem_image_retry))
                            }
                            if (onOpenExternal != null) {
                                TextButton(onClick = onOpenExternal) {
                                    Text(stringResource(R.string.designsystem_image_open_in_browser))
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}
