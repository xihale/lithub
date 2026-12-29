package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme

private val DefaultWavyStrokeWidth: Dp = 2.dp
private val StaticReducedMotionBarHeight: Dp = 4.dp
private const val STATIC_REDUCED_MOTION_FILL_FRACTION: Float = 0.35f
private const val STATIC_REDUCED_MOTION_CENTER_FRACTION: Float = 0.5f

/**
 * Theme-aware wrapper around Material 3 [LinearWavyProgressIndicator] that honors
 * [LitHubTheme.reducedMotion].
 *
 * Renders [LinearWavyProgressIndicator] when [LitHubTheme.reducedMotion] is `false`. When
 * [LitHubTheme.reducedMotion] is `true`, renders a calm static full-width 0dp-corner linear bar
 * with a [trackColor] hairline track and a [color] primary accent fill, mirroring the draw-phase
 * static fallback pattern in [LitHubShimmerBox].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LitHubWavyProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = LitHubTheme.extendedColors.hairline,
    strokeWidth: Dp = DefaultWavyStrokeWidth,
) {
    if (LitHubTheme.reducedMotion) {
        Box(
            modifier =
                modifier
                    .fillMaxWidth()
                    .height(StaticReducedMotionBarHeight)
                    .semantics(mergeDescendants = true) {
                        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    }.drawWithCache {
                        val fillWidth = size.width * STATIC_REDUCED_MOTION_FILL_FRACTION
                        val fillLeft = (size.width - fillWidth) * STATIC_REDUCED_MOTION_CENTER_FRACTION
                        onDrawBehind {
                            drawRect(color = trackColor)
                            drawRect(
                                color = color,
                                topLeft = Offset(x = fillLeft, y = 0f),
                                size = Size(width = fillWidth, height = size.height),
                            )
                        }
                    },
        )
        return
    }

    val density = LocalDensity.current
    val wavyStroke =
        remember(density, strokeWidth) {
            Stroke(
                width = with(density) { strokeWidth.toPx() },
                cap = StrokeCap.Round,
            )
        }
    LinearWavyProgressIndicator(
        modifier = modifier,
        color = color,
        trackColor = trackColor,
        stroke = wavyStroke,
        trackStroke = wavyStroke,
    )
}
