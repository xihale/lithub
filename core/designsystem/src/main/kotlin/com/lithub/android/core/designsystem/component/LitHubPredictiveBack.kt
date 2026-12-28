package com.lithub.android.core.designsystem.component

import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Standardized system-back interceptor for in-screen transient modes (e.g., active search mode,
 * multi-select triage mode, diff line-range selection) that are not separate Navigation 3 entries
 * and should exit cleanly without shrinking/revealing a parent screen.
 *
 * For full-screen in-screen subpages or overlays that reveal parent content during edge-swipe
 * gestures, use [LitHubPredictiveBackContainer] instead.
 */
@Composable
fun LitHubBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit,
) {
    BackHandler(enabled = enabled, onBack = onBack)
}

/**
 * Unified 1:1 linear predictive-back card transform shared between [LitHubPredictiveBackContainer]
 * and custom keep-alive hosts (e.g., top-level tabs returning to Today).
 */
fun Modifier.litHubPredictiveBackCard(
    progress: () -> Float,
    isLeftEdge: () -> Boolean,
    reducedMotion: Boolean,
    cornerRadiusPx: Float,
    shadowElevationPx: Float,
    alphaOverride: () -> Float = { 1f },
    maxScaleDelta: Float = LitHubMotion.PredictiveBackScaleDelta,
    maxShiftFraction: Float = LitHubMotion.PredictiveBackShiftFraction,
): Modifier =
    graphicsLayer {
        val p = progress().coerceIn(0f, 1f)
        val baseAlpha = alphaOverride()
        if (reducedMotion) {
            alpha = baseAlpha * (1f - p * 0.25f)
            scaleX = 1f
            scaleY = 1f
            translationX = 0f
            clip = false
            shadowElevation = 0f
        } else if (p > 0.001f) {
            val scale = 1f - (p * maxScaleDelta)
            scaleX = scale
            scaleY = scale
            val left = isLeftEdge()
            transformOrigin =
                TransformOrigin(
                    pivotFractionX =
                        if (left) {
                            LitHubMotion.PredictiveBackPivotLeftEdge
                        } else {
                            LitHubMotion.PredictiveBackPivotRightEdge
                        },
                    pivotFractionY = 0.5f,
                )
            translationX =
                if (left) {
                    p * size.width * maxShiftFraction
                } else {
                    -p * size.width * maxShiftFraction
                }
            // Predictive back animation progressively rounds the transitioning screen surface.
            shape =
                @Suppress("NonZeroStructuralCornerRadius")
                RoundedCornerShape(p * cornerRadiusPx)
            clip = true
            shadowElevation = p * shadowElevationPx
            alpha = baseAlpha
        } else {
            scaleX = 1f
            scaleY = 1f
            translationX = 0f
            clip = false
            shadowElevation = 0f
            alpha = baseAlpha
        }
    }

/**
 * Predictive-back container for full-screen overlays and in-screen subpages that are not
 * directly hosted as separate Navigation 3 entries.
 *
 * Uses the unified Android-native linear 1:1 predictive-back style defined in [LitHubMotion]:
 * - scale `1.0 -> 0.92`, edge-biased pivot (`0.85` left / `0.15` right), shift `±4%` width
 *   (stays inside viewport), corners `0 -> 16dp`, subtle shadow `0 -> 4dp`, scrim `0.12`
 * - reads gesture progress strictly inside [graphicsLayer] and [drawBehind] to avoid
 *   per-frame recomposition at 120Hz during edge-swipe gestures
 * - respects [LitHubTheme.reducedMotion]
 * - avoids snap-back jump on release:
 *   - set [dismissHandlesExit] = `true` when [onBack] triggers an enclosing or inner
 *     `AnimatedVisibility`/`AnimatedContent` exit transition
 *   - keep default `false` for conditional overlays (`if (show) Overlay()`) so the card
 *     finishes exiting cleanly from the release point before unmounting
 */
@Composable
fun LitHubPredictiveBackContainer(
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showScrim: Boolean = true,
    dismissHandlesExit: Boolean = false,
    interceptExit: Boolean = false,
    applyTransformToContent: Boolean = true,
    maxScaleDelta: Float = LitHubMotion.PredictiveBackScaleDelta,
    maxShiftFraction: Float = LitHubMotion.PredictiveBackShiftFraction,
    maxCornerRadius: Dp = LitHubMotion.PredictiveBackCornerRadius,
    maxShadowElevation: Dp = LitHubMotion.PredictiveBackShadowElevation,
    onProgressChanged: ((progress: Float, isLeftEdge: Boolean) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val commitAlpha = remember { Animatable(1f) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var heldForExit by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val latestOnBack by rememberUpdatedState(onBack)
    val latestOnProgressChanged by rememberUpdatedState(onProgressChanged)
    val latestDismissHandlesExit by rememberUpdatedState(dismissHandlesExit)
    val latestInterceptExit by rememberUpdatedState(interceptExit)
    val reducedMotion = LitHubTheme.reducedMotion
    val haptics = rememberLitHubHaptics()

    LaunchedEffect(enabled) {
        if (enabled) {
            if (heldForExit || progress.value != 0f || commitAlpha.value != 1f) {
                heldForExit = false
                progress.snapTo(0f)
                commitAlpha.snapTo(1f)
                latestOnProgressChanged?.invoke(0f, swipeEdge == BackEventCompat.EDGE_LEFT)
            }
        } else if (heldForExit) {
            // Keep transform intact while parent/child AnimatedVisibility/AnimatedContent exits,
            // then reset quietly once the exit animation has completed.
            delay(EXIT_HOLD_RESET_DELAY_MS)
            heldForExit = false
            progress.snapTo(0f)
            commitAlpha.snapTo(1f)
            latestOnProgressChanged?.invoke(0f, swipeEdge == BackEventCompat.EDGE_LEFT)
        } else if (progress.value != 0f || commitAlpha.value != 1f) {
            progress.snapTo(0f)
            commitAlpha.snapTo(1f)
            latestOnProgressChanged?.invoke(0f, swipeEdge == BackEventCompat.EDGE_LEFT)
        }
    }

    PredictiveBackHandler(enabled = enabled) { backEvents ->
        try {
            backEvents.collect { event ->
                swipeEdge = event.swipeEdge
                val p = event.progress.coerceIn(0f, 1f)
                progress.snapTo(p)
                latestOnProgressChanged?.invoke(p, event.swipeEdge == BackEventCompat.EDGE_LEFT)
            }
        } catch (cancellation: CancellationException) {
            val isLeft = swipeEdge == BackEventCompat.EDGE_LEFT
            coroutineScope.launch {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = LitHubMotion.FastFloatSpatialSpec,
                ) {
                    latestOnProgressChanged?.invoke(value, isLeft)
                }
            }
            throw cancellation
        }

        val isLeft = swipeEdge == BackEventCompat.EDGE_LEFT
        val currentProgress = progress.value
        haptics.gestureActivate()

        if (latestInterceptExit) {
            latestOnBack()
            if (currentProgress > 0.001f) {
                coroutineScope.launch {
                    commitAlpha.snapTo(1f)
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = LitHubMotion.FastFloatSpatialSpec,
                    ) {
                        latestOnProgressChanged?.invoke(value, isLeft)
                    }
                }
            } else {
                progress.snapTo(0f)
                commitAlpha.snapTo(1f)
                latestOnProgressChanged?.invoke(0f, isLeft)
            }
        } else if (latestDismissHandlesExit) {
            if (currentProgress > 0.001f && !reducedMotion) {
                heldForExit = true
            }
            latestOnBack()
        } else if (currentProgress > 0.001f) {
            val remainingMs =
                (COMMIT_EXIT_DURATION_MS * (1f - currentProgress).coerceIn(0.45f, 1f))
                    .roundToInt()
                    .coerceAtLeast(64)
            val exitSpec =
                tween<Float>(
                    durationMillis = remainingMs,
                    easing = LitHubMotion.EmphasizedDecelerateEasing,
                )
            coroutineScope.launch {
                launch {
                    progress.animateTo(targetValue = 1f, animationSpec = exitSpec) {
                        latestOnProgressChanged?.invoke(value, isLeft)
                    }
                }
                commitAlpha.animateTo(targetValue = 0f, animationSpec = exitSpec)
                latestOnBack()
                progress.snapTo(0f)
                commitAlpha.snapTo(1f)
                latestOnProgressChanged?.invoke(0f, isLeft)
            }
        } else {
            latestOnBack()
            progress.snapTo(0f)
            commitAlpha.snapTo(1f)
            latestOnProgressChanged?.invoke(0f, isLeft)
        }
    }

    val density = LocalDensity.current
    val maxCornerPx = with(density) { maxCornerRadius.toPx() }
    val maxShadowPx = with(density) { maxShadowElevation.toPx() }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .drawBehind {
                    if (showScrim && applyTransformToContent && (enabled || heldForExit)) {
                        val p = progress.value
                        if (p > 0.001f) {
                            drawRect(
                                Color.Black.copy(
                                    alpha = (1f - p) * LitHubMotion.PredictiveBackScrimAlpha * commitAlpha.value,
                                ),
                            )
                        }
                    }
                },
    ) {
        if (applyTransformToContent) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .litHubPredictiveBackCard(
                            progress = { if (enabled || heldForExit) progress.value else 0f },
                            isLeftEdge = { swipeEdge == BackEventCompat.EDGE_LEFT },
                            reducedMotion = reducedMotion,
                            cornerRadiusPx = maxCornerPx,
                            shadowElevationPx = maxShadowPx,
                            alphaOverride = { if (enabled || heldForExit) commitAlpha.value else 1f },
                            maxScaleDelta = maxScaleDelta,
                            maxShiftFraction = maxShiftFraction,
                        ),
            ) {
                content()
            }
        } else {
            content()
        }
    }
}

private const val COMMIT_EXIT_DURATION_MS = 130
private const val EXIT_HOLD_RESET_DELAY_MS = 180L
