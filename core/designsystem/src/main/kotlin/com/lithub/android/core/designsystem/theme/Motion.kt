package com.lithub.android.core.designsystem.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * Unified 120Hz MD3 Expressive motion language for LitHub.
 *
 * Guidelines:
 * - Use spatial springs for position, scale, and bounds changes (interruptible at 120Hz).
 * - Use non-overshooting effects tweens for alpha and color transitions.
 * - Prefer draw/graphicsLayer animations over layout-thrashing modifiers.
 */
object LitHubMotion {
    // MD3 Expressive easing curves
    val EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    // Snappy 120Hz-tuned durations
    const val ExitDurationMs = 80
    const val FastDurationMs = 110
    const val StandardDurationMs = 150
    const val EmphasizedDurationMs = 200

    // Pre-allocated specs for hot paths (zero per-recomposition allocation)
    val PressScaleSpec: SpringSpec<Float> = spring(
        dampingRatio = 0.88f,
        stiffness = 1600f,
    )

    val ColorSpec: FiniteAnimationSpec<Color> = tween(
        durationMillis = FastDurationMs,
        easing = EmphasizedEasing,
    )

    val ListItemPlacementSpec: SpringSpec<IntOffset> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 900f,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    )

    val ListItemFadeSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = FastDurationMs,
        easing = EmphasizedDecelerateEasing,
    )

    val FastFloatEffectsSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = FastDurationMs,
        easing = EmphasizedDecelerateEasing,
    )

    val DefaultFloatEffectsSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = StandardDurationMs,
        easing = EmphasizedEasing,
    )

    val ExitFloatEffectsSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = ExitDurationMs,
        easing = EmphasizedAccelerateEasing,
    )

    val DefaultOffsetSpatialSpec: SpringSpec<IntOffset> = spring(
        dampingRatio = 0.92f,
        stiffness = 1100f,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    )

    val DefaultSizeSpatialSpec: SpringSpec<IntSize> = spring(
        dampingRatio = 0.95f,
        stiffness = 1100f,
        visibilityThreshold = IntSize.VisibilityThreshold,
    )

    val FastFloatSpatialSpec: SpringSpec<Float> = spring(
        dampingRatio = 0.90f,
        stiffness = 1600f,
    )

    val DefaultFloatSpatialSpec: SpringSpec<Float> = spring(
        dampingRatio = 0.92f,
        stiffness = 1100f,
    )

    private val ExpressiveFloatSpatialSpec: SpringSpec<Float> = spring(
        dampingRatio = 0.82f,
        stiffness = 850f,
    )

    // Generic factories for arbitrary animated value types (Dp, Float, IntOffset, etc.)
    // Reuse the pre-allocated specs above; the spec objects are type-erased and carry no
    // value-typed state when no visibilityThreshold is supplied.
    @Suppress("UNCHECKED_CAST")
    fun <T> fastSpatialSpec(): SpringSpec<T> = FastFloatSpatialSpec as SpringSpec<T>

    @Suppress("UNCHECKED_CAST")
    fun <T> defaultSpatialSpec(): SpringSpec<T> = DefaultFloatSpatialSpec as SpringSpec<T>

    @Suppress("UNCHECKED_CAST")
    fun <T> expressiveSpatialSpec(): SpringSpec<T> = ExpressiveFloatSpatialSpec as SpringSpec<T>

    @Suppress("UNCHECKED_CAST")
    fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = FastFloatEffectsSpec as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = DefaultFloatEffectsSpec as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    fun <T> exitEffectsSpec(): FiniteAnimationSpec<T> = ExitFloatEffectsSpec as FiniteAnimationSpec<T>

    // --- Shared Transition Presets ---

    /**
     * Smooth, non-jarring skeleton -> loaded content crossfade.
     */
    fun skeletonToContentTransform(): ContentTransform = ContentTransform(
        targetContentEnter = fadeIn(DefaultFloatEffectsSpec),
        initialContentExit = fadeOut(ExitFloatEffectsSpec),
        sizeTransform = null,
    )

    /**
     * Fast, responsive tab / filter / segment content switch.
     * Pass [direction] = +1 (moving forward/right), -1 (moving backward/left), or 0 (crossfade).
     */
    fun tabSwitchTransform(direction: Int = 0): ContentTransform {
        return if (direction == 0) {
            ContentTransform(
                targetContentEnter = fadeIn(FastFloatEffectsSpec) +
                    scaleIn(initialScale = 0.985f, animationSpec = FastFloatSpatialSpec),
                initialContentExit = fadeOut(ExitFloatEffectsSpec),
                sizeTransform = null,
            )
        } else {
            val dir = if (direction > 0) 1 else -1
            ContentTransform(
                targetContentEnter = slideInHorizontally(DefaultOffsetSpatialSpec) { fullWidth -> dir * (fullWidth / 22) } +
                    fadeIn(FastFloatEffectsSpec),
                initialContentExit = slideOutHorizontally(DefaultOffsetSpatialSpec) { fullWidth -> -dir * (fullWidth / 22) } +
                    fadeOut(ExitFloatEffectsSpec),
                sizeTransform = null,
            )
        }
    }

    /**
     * Crisp vertical expand/collapse for inline sections, diffs, and details cards.
     */
    fun expandEnter(expandFrom: Alignment.Vertical = Alignment.Top): EnterTransition =
        fadeIn(FastFloatEffectsSpec) +
            expandVertically(
                animationSpec = DefaultSizeSpatialSpec,
                expandFrom = expandFrom,
            )

    fun collapseExit(shrinkTowards: Alignment.Vertical = Alignment.Top): ExitTransition =
        fadeOut(ExitFloatEffectsSpec) +
            shrinkVertically(
                animationSpec = DefaultSizeSpatialSpec,
                shrinkTowards = shrinkTowards,
            )

    /**
     * Subtle scale + fade for overlays, lock screens, and floating panels.
     */
    fun overlayEnter(): EnterTransition =
        fadeIn(DefaultFloatEffectsSpec) +
            scaleIn(initialScale = 0.96f, animationSpec = DefaultFloatSpatialSpec)

    fun overlayExit(): ExitTransition =
        fadeOut(ExitFloatEffectsSpec) +
            scaleOut(targetScale = 0.96f, animationSpec = FastFloatSpatialSpec)

    /**
     * Bottom navigation bar reveal/hide synchronized with detail navigation.
     */
    fun bottomBarEnter(): EnterTransition =
        slideInVertically(DefaultOffsetSpatialSpec) { it } + fadeIn(FastFloatEffectsSpec)

    fun bottomBarExit(): ExitTransition =
        slideOutVertically(DefaultOffsetSpatialSpec) { it } + fadeOut(ExitFloatEffectsSpec)

    /**
     * Navigation push transition: subtle horizontal slide + fade, with subtle depth recede
     * on the outgoing detail screen and zero blank flash over the mounted tabs host.
     */
    fun screenPushTransform(fromTabsHost: Boolean): ContentTransform {
        val enter = slideInHorizontally(DefaultOffsetSpatialSpec) { fullWidth -> fullWidth / 5 } +
            fadeIn(FastFloatEffectsSpec)
        val exit = if (fromTabsHost) {
            ExitTransition.None
        } else {
            slideOutHorizontally(DefaultOffsetSpatialSpec) { fullWidth -> -fullWidth / 10 } +
                scaleOut(targetScale = 0.97f, animationSpec = DefaultFloatSpatialSpec) +
                fadeOut(ExitFloatEffectsSpec)
        }
        return enter togetherWith exit
    }

    /**
     * Symmetric navigation pop transition matching [screenPushTransform].
     */
    fun screenPopTransform(toTabsHost: Boolean): ContentTransform {
        val enter = if (toTabsHost) {
            EnterTransition.None
        } else {
            slideInHorizontally(DefaultOffsetSpatialSpec) { fullWidth -> -fullWidth / 10 } +
                scaleIn(initialScale = 0.97f, animationSpec = DefaultFloatSpatialSpec) +
                fadeIn(FastFloatEffectsSpec)
        }
        val exit = slideOutHorizontally(DefaultOffsetSpatialSpec) { fullWidth -> fullWidth / 5 } +
            fadeOut(ExitFloatEffectsSpec)
        return enter togetherWith exit
    }

    // --- Unified 1:1 Predictive Back Tokens (Android native style) ---
    const val PredictiveBackScaleDelta = 0.08f
    const val PredictiveBackShiftFraction = 0.04f
    val PredictiveBackCornerRadius: Dp = 16.dp
    val PredictiveBackShadowElevation: Dp = 4.dp
    const val PredictiveBackScrimAlpha = 0.12f
    const val PredictiveBackPivotLeftEdge = 0.85f
    const val PredictiveBackPivotRightEdge = 0.15f
    const val PredictiveBackDurationMs = 140

    /**
     * Unified 1:1 finger-tracked predictive back transition for Navigation 3.
     *
     * Matches [com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer]:
     * linear 1:1 tracking, scale 1.0 -> 0.92, edge-biased pivot (`0.85` left / `0.15` right),
     * horizontal shift ±4% width (keeping all four rounded corners inside the viewport),
     * restrained 16dp corners & 4dp elevation applied only during predictive-back gestures,
     * with subtle reveal underneath.
     */
    fun predictivePopTransform(
        isLeftEdge: Boolean,
        toTabsHost: Boolean,
        reducedMotion: Boolean = false,
    ): ContentTransform {
        val linearFloatSpec = tween<Float>(
            durationMillis = PredictiveBackDurationMs,
            easing = LinearEasing,
        )
        if (reducedMotion) {
            val exitFade = fadeOut(
                animationSpec = linearFloatSpec,
                targetAlpha = 0f,
            )
            return if (toTabsHost) {
                EnterTransition.None togetherWith exitFade
            } else {
                fadeIn(animationSpec = linearFloatSpec, initialAlpha = 0.7f) togetherWith exitFade
            }
        }
        val exitTransformOrigin = TransformOrigin(
            pivotFractionX = if (isLeftEdge) PredictiveBackPivotLeftEdge else PredictiveBackPivotRightEdge,
            pivotFractionY = 0.5f,
        )
        val exitSlideOffset: (Int) -> Int = { fullWidth ->
            val shift = (fullWidth * PredictiveBackShiftFraction).toInt()
            if (isLeftEdge) shift else -shift
        }
        val linearOffsetSpec = tween<IntOffset>(
            durationMillis = PredictiveBackDurationMs,
            easing = LinearEasing,
        )
        val exitTransition = scaleOut(
            targetScale = 1f - PredictiveBackScaleDelta,
            transformOrigin = exitTransformOrigin,
            animationSpec = linearFloatSpec,
        ) + slideOutHorizontally(
            animationSpec = linearOffsetSpec,
            targetOffsetX = exitSlideOffset,
        )
        return if (toTabsHost) {
            EnterTransition.None togetherWith exitTransition
        } else {
            val enterTransition = scaleIn(
                initialScale = 0.96f,
                animationSpec = linearFloatSpec,
            ) + fadeIn(
                animationSpec = linearFloatSpec,
                initialAlpha = 0.88f,
            )
            enterTransition togetherWith exitTransition
        }
    }
}
