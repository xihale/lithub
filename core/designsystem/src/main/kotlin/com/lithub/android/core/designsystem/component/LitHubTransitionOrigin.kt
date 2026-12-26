package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.lithub.android.core.designsystem.theme.LitHubMotion
import kotlin.math.abs

/**
 * Snapshot of the element/touch position that triggered a navigation transition.
 *
 * When [bounds] is provided, the container transform expands from and collapses back to that
 * exact rectangle. Otherwise, a rounded row-like anchor rect is synthesized around [touchPoint].
 */
@Immutable
data class LitHubTransitionOrigin(
    val touchPoint: Offset? = null,
    val bounds: Rect? = null,
    val cornerRadius: Dp = LitHubMotion.ContainerTransformCornerRadius,
) {
    /**
     * Resolves a normalized [TransformOrigin] inside a container of [containerSize].
     * Falls back to center when no touch or bounds information is available.
     */
    fun toTransformOrigin(containerSize: Size): TransformOrigin {
        if (containerSize.width <= 0f || containerSize.height <= 0f) {
            return TransformOrigin.Center
        }
        val anchorCenter = bounds?.center ?: touchPoint ?: return TransformOrigin.Center
        return TransformOrigin(
            pivotFractionX = (anchorCenter.x / containerSize.width).coerceIn(0.05f, 0.95f),
            pivotFractionY = (anchorCenter.y / containerSize.height).coerceIn(0.05f, 0.95f),
        )
    }

    /**
     * Resolves the starting rectangle in root/container coordinates.
     */
    fun resolveStartRect(
        containerSize: Size,
        density: Density,
    ): Rect {
        if (containerSize.width <= 0f || containerSize.height <= 0f) {
            return Rect.Zero
        }
        bounds?.let { raw ->
            val clampedLeft = raw.left.coerceIn(0f, containerSize.width)
            val clampedTop = raw.top.coerceIn(0f, containerSize.height)
            val clampedRight = raw.right.coerceIn(clampedLeft + 1f, containerSize.width)
            val clampedBottom = raw.bottom.coerceIn(clampedTop + 1f, containerSize.height)
            if (clampedRight - clampedLeft >= 16f && clampedBottom - clampedTop >= 16f) {
                return Rect(clampedLeft, clampedTop, clampedRight, clampedBottom)
            }
        }
        val center = touchPoint ?: Offset(containerSize.width * 0.5f, containerSize.height * 0.5f)
        val fallbackWidth = containerSize.width * 0.92f
        val fallbackHeight = with(density) { 76.dp.toPx() }.coerceAtMost(containerSize.height * 0.4f)
        val left = ((containerSize.width - fallbackWidth) * 0.5f).coerceAtLeast(0f)
        val right = (left + fallbackWidth).coerceAtMost(containerSize.width)
        val top =
            (center.y - fallbackHeight * 0.5f).coerceIn(
                0f,
                (containerSize.height - fallbackHeight).coerceAtLeast(0f),
            )
        val bottom = (top + fallbackHeight).coerceAtMost(containerSize.height)
        return Rect(left, top, right, bottom)
    }
}

/**
 * Tracks the most recent pointer interaction and remembers per-route [LitHubTransitionOrigin]
 * snapshots so popping a detail screen collapses back toward the exact element that opened it.
 */
class LitHubTransitionOriginTracker {
    var lastTouchPoint: Offset? = null
        private set

    var lastOrigin: LitHubTransitionOrigin = LitHubTransitionOrigin()
        private set

    private val originsByKey = mutableMapOf<Any, LitHubTransitionOrigin>()

    fun recordTouch(position: Offset) {
        lastTouchPoint = position
    }

    /**
     * Associates the latest touch position with [key] right before navigation pushes [key].
     */
    fun captureFor(
        key: Any,
        bounds: Rect? = null,
        cornerRadius: Dp = LitHubMotion.ContainerTransformCornerRadius,
    ) {
        val origin =
            LitHubTransitionOrigin(
                touchPoint = lastTouchPoint,
                bounds = bounds,
                cornerRadius = cornerRadius,
            )
        originsByKey[key] = origin
        lastOrigin = origin
    }

    fun getOrigin(key: Any?): LitHubTransitionOrigin {
        if (key == null) return lastOrigin
        return originsByKey[key] ?: lastOrigin
    }

    fun clear() {
        originsByKey.clear()
        lastOrigin = LitHubTransitionOrigin()
    }
}

@Composable
fun rememberLitHubTransitionOriginTracker(): LitHubTransitionOriginTracker =
    remember {
        LitHubTransitionOriginTracker()
    }

val LocalLitHubTransitionOriginTracker =
    staticCompositionLocalOf<LitHubTransitionOriginTracker?> {
        null
    }

/**
 * Non-intrusively records the latest touch position inside the root container during the
 * [PointerEventPass.Initial] pass without consuming any events.
 */
fun Modifier.trackLitHubTransitionOrigin(tracker: LitHubTransitionOriginTracker): Modifier =
    pointerInput(tracker) {
        awaitEachGesture {
            val down =
                awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
            tracker.recordTouch(down.position)
            do {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change != null && !change.pressed) {
                    tracker.recordTouch(change.position)
                    break
                }
            } while (event.changes.any { it.pressed })
        }
    }

/**
 * Clips content to a rounded rectangle interpolated between [rect] and full size.
 */
private class ContainerRevealShape(
    private val rect: Rect,
    private val cornerRadiusPx: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        Outline.Rounded(
            RoundRect(
                rect = rect,
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
            ),
        )
}

/**
 * Applies a smooth container-transform reveal/collapse inside [graphicsLayer] (120Hz, zero
 * recomposition per frame).
 *
 * @param progress `0f` = collapsed at [origin], `1f` = fully expanded to the container bounds.
 * @param origin Snapshot of the tapped element or touch location.
 * @param cornerRadiusPx Starting corner radius when collapsed.
 * @param shadowElevationPx Peak shadow elevation while floating mid-transition.
 * @param minScale Floor for the uniform scale so detail typography remains legible while morphing.
 * @param reducedMotion When true, skips spatial clipping/scaling and uses a gentle fade.
 */
fun Modifier.litHubContainerTransformLayer(
    progress: () -> Float,
    origin: () -> LitHubTransitionOrigin,
    density: Density,
    cornerRadiusPx: Float,
    shadowElevationPx: Float,
    minScale: Float = LitHubMotion.ContainerTransformMinScale,
    reducedMotion: Boolean = false,
): Modifier =
    graphicsLayer {
        val p = progress().coerceIn(0f, 1f)
        if (p >= 0.999f) {
            scaleX = 1f
            scaleY = 1f
            translationX = 0f
            translationY = 0f
            alpha = 1f
            clip = false
            shadowElevation = 0f
            return@graphicsLayer
        }

        if (reducedMotion) {
            scaleX = 1f
            scaleY = 1f
            translationX = 0f
            translationY = 0f
            alpha = p
            clip = false
            shadowElevation = 0f
            return@graphicsLayer
        }

        val fullSize = size
        val fullRect = Rect(0f, 0f, fullSize.width, fullSize.height)
        val startRect = origin().resolveStartRect(fullSize, density)
        val currentRect =
            Rect(
                left = lerp(startRect.left, fullRect.left, p),
                top = lerp(startRect.top, fullRect.top, p),
                right = lerp(startRect.right, fullRect.right, p),
                bottom = lerp(startRect.bottom, fullRect.bottom, p),
            )

        val scale = lerp(minScale, 1f, p)
        val pivot = origin().toTransformOrigin(fullSize)
        transformOrigin = pivot
        scaleX = scale
        scaleY = scale

        // Slight vertical follow so the card rises out of the source row smoothly.
        val centerDeltaY = startRect.center.y - fullRect.center.y
        translationY = if (abs(centerDeltaY) > 1f) centerDeltaY * (1f - p) * 0.14f else 0f

        shape =
            ContainerRevealShape(
                rect = currentRect,
                cornerRadiusPx = (1f - p) * cornerRadiusPx,
            )
        clip = true

        // Elevation peaks around the middle of the morph and settles cleanly to 0 when landed.
        val midArc = 1f - abs(p * 2f - 1f)
        shadowElevation = midArc * shadowElevationPx

        // Fade in early on expand, fade out softly near the end on collapse.
        alpha = (p * 1.65f).coerceIn(0f, 1f)
    }
