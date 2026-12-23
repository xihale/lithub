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

    // --- Container Transform (origin-anchored zoom & expand) Tokens ---
    const val ContainerTransformEnterDurationMs = 300
    const val ContainerTransformExitDurationMs = 250
    const val ContainerTransformMinScale = 0.68f
    val ContainerTransformCornerRadius: Dp = 22.dp
    val ContainerTransformShadowElevation: Dp = 14.dp
    const val ContainerTransformScrimAlpha = 0.14f

    val ContainerTransformEnterFloatSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = ContainerTransformEnterDurationMs,
        easing = EmphasizedDecelerateEasing,
    )

    val ContainerTransformExitFloatSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = ContainerTransformExitDurationMs,
        easing = EmphasizedAccelerateEasing,
    )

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

    val ReducedMotionFadeSpec: FiniteAnimationSpec<Float> = tween(
        durationMillis = ExitDurationMs,
        easing = LinearEasing,
    )

    /**
     * Smooth, non-jarring skeleton -> loaded content crossfade.
     */
    fun skeletonToContentTransform(reducedMotion: Boolean = false): ContentTransform =
        if (reducedMotion) {
            ContentTransform(
                targetContentEnter = EnterTransition.None,
                initialContentExit = ExitTransition.None,
                sizeTransform = null,
            )
        } else {
            ContentTransform(
                targetContentEnter = fadeIn(DefaultFloatEffectsSpec),
                initialContentExit = fadeOut(ExitFloatEffectsSpec),
                sizeTransform = null,
            )
        }

    /**
     * Fast, responsive tab / filter / segment content switch.
     * Pass [direction] = +1 (moving forward/right), -1 (moving backward/left), or 0 (crossfade).
     */
    fun tabSwitchTransform(
        direction: Int = 0,
        reducedMotion: Boolean = false,
    ): ContentTransform {
        if (reducedMotion) {
            return ContentTransform(
                targetContentEnter = EnterTransition.None,
                initialContentExit = ExitTransition.None,
                sizeTransform = null,
            )
        }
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
    fun expandEnter(
        expandFrom: Alignment.Vertical = Alignment.Top,
        reducedMotion: Boolean = false,
    ): EnterTransition =
        if (reducedMotion) {
            fadeIn(ReducedMotionFadeSpec)
        } else {
            fadeIn(FastFloatEffectsSpec) +
                expandVertically(
                    animationSpec = DefaultSizeSpatialSpec,
                    expandFrom = expandFrom,
                )
        }

    fun collapseExit(
        shrinkTowards: Alignment.Vertical = Alignment.Top,
        reducedMotion: Boolean = false,
    ): ExitTransition =
        if (reducedMotion) {
            fadeOut(ReducedMotionFadeSpec)
        } else {
            fadeOut(ExitFloatEffectsSpec) +
                shrinkVertically(
                    animationSpec = DefaultSizeSpatialSpec,
                    shrinkTowards = shrinkTowards,
                )
        }

    /**
     * Subtle scale + fade for overlays, lock screens, and floating panels.
     */
    fun overlayEnter(reducedMotion: Boolean = false): EnterTransition =
        if (reducedMotion) {
            fadeIn(ReducedMotionFadeSpec)
        } else {
            fadeIn(DefaultFloatEffectsSpec) +
                scaleIn(initialScale = 0.96f, animationSpec = DefaultFloatSpatialSpec)
        }

    fun overlayExit(reducedMotion: Boolean = false): ExitTransition =
        if (reducedMotion) {
            fadeOut(ReducedMotionFadeSpec)
        } else {
            fadeOut(ExitFloatEffectsSpec) +
                scaleOut(targetScale = 0.96f, animationSpec = FastFloatSpatialSpec)
        }

    /**
     * Bottom navigation bar reveal/hide synchronized with detail navigation.
     */
    fun bottomBarEnter(reducedMotion: Boolean = false): EnterTransition =
        if (reducedMotion) {
            fadeIn(ReducedMotionFadeSpec)
        } else {
            slideInVertically(DefaultOffsetSpatialSpec) { it } + fadeIn(FastFloatEffectsSpec)
        }

    fun bottomBarExit(reducedMotion: Boolean = false): ExitTransition =
        if (reducedMotion) {
            fadeOut(ReducedMotionFadeSpec)
        } else {
            slideOutVertically(DefaultOffsetSpatialSpec) { it } + fadeOut(ExitFloatEffectsSpec)
        }

    /**
     * Navigation push transition: no horizontal slide. Keeps the entering detail screen above
     * the outgoing screen while [com.lithub.android.core.designsystem.component.litHubContainerTransformLayer]
     * expands it from the tapped element's position. Also provides a clean zoom-fade fallback
     * for embedded subpages that do not wrap with a container transform layer.
     */
    fun screenPushTransform(
        fromTabsHost: Boolean,
        reducedMotion: Boolean = false,
    ): ContentTransform {
        if (reducedMotion) {
            return ContentTransform(
                targetContentEnter = fadeIn(ReducedMotionFadeSpec),
                initialContentExit = if (fromTabsHost) ExitTransition.None else fadeOut(ReducedMotionFadeSpec),
                targetContentZIndex = 1f,
                sizeTransform = null,
            )
        }
        val enter = fadeIn(
            animationSpec = tween(
                durationMillis = ContainerTransformEnterDurationMs,
                easing = EmphasizedDecelerateEasing,
            ),
        )
        val exit = if (fromTabsHost) {
            ExitTransition.None
        } else {
            fadeOut(
                animationSpec = tween(
                    durationMillis = ContainerTransformEnterDurationMs,
                    easing = EmphasizedEasing,
                ),
                targetAlpha = 0.92f,
            )
        }
        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            targetContentZIndex = 1f,
            sizeTransform = null,
        )
    }

    /**
     * Symmetric navigation pop transition matching [screenPushTransform].
     * Places the exiting detail screen above the revealed screen (`targetContentZIndex = -1f`)
     * so it cleanly collapses back down toward its source element.
     */
    fun screenPopTransform(
        toTabsHost: Boolean,
        reducedMotion: Boolean = false,
    ): ContentTransform {
        if (reducedMotion) {
            return ContentTransform(
                targetContentEnter = if (toTabsHost) EnterTransition.None else fadeIn(ReducedMotionFadeSpec),
                initialContentExit = fadeOut(ReducedMotionFadeSpec),
                targetContentZIndex = -1f,
                sizeTransform = null,
            )
        }
        val enter = if (toTabsHost) {
            EnterTransition.None
        } else {
            fadeIn(
                animationSpec = tween(
                    durationMillis = ContainerTransformExitDurationMs,
                    easing = EmphasizedEasing,
                ),
                initialAlpha = 0.92f,
            )
        }
        val exit = fadeOut(
            animationSpec = tween(
                durationMillis = ContainerTransformExitDurationMs,
                easing = EmphasizedAccelerateEasing,
            ),
            targetAlpha = 0.0f,
        )
        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            targetContentZIndex = -1f,
            sizeTransform = null,
        )
    }

    /**
     * Origin-anchored container enter/exit presets for embedded subpages and overlays that
     * do not use Navigation 3's [NavDisplay].
     */
    fun containerEnter(
        transformOrigin: TransformOrigin = TransformOrigin.Center,
        reducedMotion: Boolean = false,
    ): EnterTransition =
        if (reducedMotion) {
            fadeIn(ReducedMotionFadeSpec)
        } else {
            fadeIn(tween(ContainerTransformEnterDurationMs, easing = EmphasizedDecelerateEasing)) +
                scaleIn(
                    initialScale = 0.88f,
                    transformOrigin = transformOrigin,
                    animationSpec = tween(ContainerTransformEnterDurationMs, easing = EmphasizedDecelerateEasing),
                )
        }

    fun containerExit(
        transformOrigin: TransformOrigin = TransformOrigin.Center,
        reducedMotion: Boolean = false,
    ): ExitTransition =
        if (reducedMotion) {
            fadeOut(ReducedMotionFadeSpec)
        } else {
            fadeOut(tween(ContainerTransformExitDurationMs, easing = EmphasizedAccelerateEasing)) +
                scaleOut(
                    targetScale = 0.88f,
                    transformOrigin = transformOrigin,
                    animationSpec = tween(ContainerTransformExitDurationMs, easing = EmphasizedAccelerateEasing),
                )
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
     * No longer slides horizontally off the side: keeps the exiting detail screen above the
     * revealed screen (`targetContentZIndex = -1f`) while [DetailScreenContainer] collapses it
     * 1:1 back toward its source element position via
     * [com.lithub.android.core.designsystem.component.litHubContainerTransformLayer].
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
                ContentTransform(
                    targetContentEnter = EnterTransition.None,
                    initialContentExit = exitFade,
                    targetContentZIndex = -1f,
                    sizeTransform = null,
                )
            } else {
                ContentTransform(
                    targetContentEnter = fadeIn(animationSpec = linearFloatSpec, initialAlpha = 0.7f),
                    initialContentExit = exitFade,
                    targetContentZIndex = -1f,
                    sizeTransform = null,
                )
            }
        }
        val exitTransition = fadeOut(
            animationSpec = linearFloatSpec,
            targetAlpha = 0.0f,
        )
        val enterTransition = if (toTabsHost) {
            EnterTransition.None
        } else {
            fadeIn(
                animationSpec = linearFloatSpec,
                initialAlpha = 0.90f,
            )
        }
        return ContentTransform(
            targetContentEnter = enterTransition,
            initialContentExit = exitTransition,
            targetContentZIndex = -1f,
            sizeTransform = null,
        )
    }
}
