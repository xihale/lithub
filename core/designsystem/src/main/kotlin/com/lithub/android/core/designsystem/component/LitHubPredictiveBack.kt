package com.lithub.android.core.designsystem.component

import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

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
 * Predictive-back container for full-screen overlays and in-screen subpages that are not
 * directly hosted as separate Navigation 3 entries.
 *
 * Reads gesture progress strictly inside [graphicsLayer] and [drawBehind] to avoid
 * per-frame recomposition at 120Hz during edge-swipe gestures.
 */
@Composable
fun LitHubPredictiveBackContainer(
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showScrim: Boolean = true,
    maxScaleDelta: Float = 0.10f,
    maxShiftDp: Dp = 24.dp,
    maxCornerRadius: Dp = 28.dp,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val coroutineScope = rememberCoroutineScope()
    val latestOnBack by rememberUpdatedState(onBack)
    val haptics = rememberLitHubHaptics()

    LaunchedEffect(enabled) {
        if (!enabled && progress.value != 0f) {
            progress.snapTo(0f)
        }
    }

    PredictiveBackHandler(enabled = enabled) { backEvents ->
        try {
            backEvents.collect { event ->
                swipeEdge = event.swipeEdge
                progress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            haptics.gestureActivate()
            latestOnBack()
            progress.snapTo(0f)
        } catch (cancellation: CancellationException) {
            coroutineScope.launch {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = LitHubMotion.FastFloatSpatialSpec,
                )
            }
            throw cancellation
        }
    }

    val density = LocalDensity.current
    val maxShiftPx = with(density) { maxShiftDp.toPx() }
    val maxCornerPx = with(density) { maxCornerRadius.toPx() }
    val maxShadowPx = with(density) { 16.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                if (showScrim) {
                    val p = progress.value
                    if (p > 0.001f) {
                        drawRect(Color.Black.copy(alpha = (1f - p) * 0.16f))
                    }
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value
                    if (p > 0.001f) {
                        val eased = FastOutSlowInEasing.transform(p)
                        val scale = 1f - (eased * maxScaleDelta)
                        scaleX = scale
                        scaleY = scale
                        val isLeftEdge = swipeEdge == BackEventCompat.EDGE_LEFT
                        transformOrigin = TransformOrigin(
                            pivotFractionX = if (isLeftEdge) 0.85f else 0.15f,
                            pivotFractionY = 0.5f,
                        )
                        translationX = if (isLeftEdge) {
                            eased * maxShiftPx
                        } else {
                            -eased * maxShiftPx
                        }
                        shape = RoundedCornerShape(eased * maxCornerPx)
                        clip = true
                        shadowElevation = eased * maxShadowPx
                    }
                },
        ) {
            content()
        }
    }
}
