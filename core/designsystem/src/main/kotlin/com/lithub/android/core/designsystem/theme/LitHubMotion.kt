package com.lithub.android.core.designsystem.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    val ExitDurationMs = 80
    val FastDurationMs = 110
    val StandardDurationMs = 150

    // --- Container Transform (origin-anchored zoom & expand) Tokens ---
    val ContainerTransformEnterDurationMs = 300
    val ContainerTransformExitDurationMs = 250
    val ContainerTransformMinScale = 0.68f
    val ContainerTransformCornerRadius: Dp = 22.dp
    val ContainerTransformShadowElevation: Dp = 14.dp
    val ContainerTransformScrimAlpha = 0.14f

    val ContainerTransformEnterFloatSpec: FiniteAnimationSpec<Float> =
        tween(
            durationMillis = ContainerTransformEnterDurationMs,
            easing = EmphasizedDecelerateEasing,
        )

    val ContainerTransformExitFloatSpec: FiniteAnimationSpec<Float> =
        tween(
            durationMillis = ContainerTransformExitDurationMs,
            easing = EmphasizedAccelerateEasing,
        )

    // Pre-allocated specs for hot paths (zero per-recomposition allocation)
    val PressScaleSpec: SpringSpec<Float> =
        spring(
            dampingRatio = 0.88f,
            stiffness = 1600f,
        )

    val ColorSpec: FiniteAnimationSpec<Color> =
        tween(
            durationMillis = FastDurationMs,
            easing = EmphasizedEasing,
        )

    val ListItemPlacementSpec: SpringSpec<IntOffset> =
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 900f,
            visibilityThreshold = IntOffset.VisibilityThreshold,
        )

    val ListItemFadeSpec: FiniteAnimationSpec<Float> =
        tween(
            durationMillis = FastDurationMs,
            easing = EmphasizedDecelerateEasing,
        )

    val FastFloatEffectsSpec: FiniteAnimationSpec<Float> =
        tween(
            durationMillis = FastDurationMs,
            easing = EmphasizedDecelerateEasing,
        )

    val DefaultFloatEffectsSpec: FiniteAnimationSpec<Float> =
        tween(
            durationMillis = StandardDurationMs,
            easing = EmphasizedEasing,
        )

    val ExitFloatEffectsSpec: FiniteAnimationSpec<Float> =
        tween(
            durationMillis = ExitDurationMs,
            easing = EmphasizedAccelerateEasing,
        )

    val DefaultOffsetSpatialSpec: SpringSpec<IntOffset> =
        spring(
            dampingRatio = 0.92f,
            stiffness = 1100f,
            visibilityThreshold = IntOffset.VisibilityThreshold,
        )

    val DefaultSizeSpatialSpec: SpringSpec<IntSize> =
        spring(
            dampingRatio = 0.95f,
            stiffness = 1100f,
            visibilityThreshold = IntSize.VisibilityThreshold,
        )

    val FastFloatSpatialSpec: SpringSpec<Float> =
        spring(
            dampingRatio = 0.90f,
            stiffness = 1600f,
        )

    val DefaultFloatSpatialSpec: SpringSpec<Float> =
        spring(
            dampingRatio = 0.92f,
            stiffness = 1100f,
        )

    // Generic factories for arbitrary animated value types (Dp, Float, IntOffset, etc.)
    // Reuse the pre-allocated specs above; the spec objects are type-erased and carry no
    // value-typed state when no visibilityThreshold is supplied.
    @Suppress("UNCHECKED_CAST")
    fun <T> fastSpatialSpec(): SpringSpec<T> = FastFloatSpatialSpec as SpringSpec<T>

    @Suppress("UNCHECKED_CAST")
    fun <T> defaultSpatialSpec(): SpringSpec<T> = DefaultFloatSpatialSpec as SpringSpec<T>

    @Suppress("UNCHECKED_CAST")
    fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = FastFloatEffectsSpec as FiniteAnimationSpec<T>

    @Suppress("UNCHECKED_CAST")
    fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = DefaultFloatEffectsSpec as FiniteAnimationSpec<T>

    private val SnapSpec: FiniteAnimationSpec<Any?> = snap()

    @Suppress("UNCHECKED_CAST")
    fun <T> snapSpec(): FiniteAnimationSpec<T> = SnapSpec as FiniteAnimationSpec<T>

    @Composable
    @ReadOnlyComposable
    fun <T> specOrSnap(
        spec: FiniteAnimationSpec<T>,
        reducedMotion: Boolean = LitHubTheme.reducedMotion,
    ): FiniteAnimationSpec<T> = if (reducedMotion) snapSpec() else spec

    @Composable
    @ReadOnlyComposable
    fun <T> spatialSpec(
        fast: Boolean = false,
        reducedMotion: Boolean = LitHubTheme.reducedMotion,
    ): FiniteAnimationSpec<T> =
        if (reducedMotion) {
            snapSpec()
        } else if (fast) {
            fastSpatialSpec()
        } else {
            defaultSpatialSpec()
        }

    @Composable
    @ReadOnlyComposable
    fun <T> effectsSpec(
        fast: Boolean = true,
        reducedMotion: Boolean = LitHubTheme.reducedMotion,
    ): FiniteAnimationSpec<T> =
        if (reducedMotion) {
            snapSpec()
        } else if (fast) {
            fastEffectsSpec()
        } else {
            defaultEffectsSpec()
        }

    @Composable
    @ReadOnlyComposable
    fun colorSpec(reducedMotion: Boolean = LitHubTheme.reducedMotion): FiniteAnimationSpec<Color> =
        if (reducedMotion) snapSpec() else ColorSpec

    @Composable
    @ReadOnlyComposable
    fun pressScaleSpec(reducedMotion: Boolean = LitHubTheme.reducedMotion): FiniteAnimationSpec<Float> =
        if (reducedMotion) snapSpec() else PressScaleSpec

    // --- Shared Transition Presets ---

    val ReducedMotionFadeSpec: FiniteAnimationSpec<Float> =
        tween(
            durationMillis = ExitDurationMs,
            easing = LinearEasing,
        )

    /**
     * Smooth, non-jarring skeleton -> loaded content crossfade.
     */
    fun skeletonToContentTransform(reducedMotion: Boolean): ContentTransform =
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
        reducedMotion: Boolean,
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
                targetContentEnter =
                    fadeIn(FastFloatEffectsSpec) +
                        scaleIn(initialScale = 0.985f, animationSpec = FastFloatSpatialSpec),
                initialContentExit = fadeOut(ExitFloatEffectsSpec),
                sizeTransform = null,
            )
        } else {
            val dir = if (direction > 0) 1 else -1
            ContentTransform(
                targetContentEnter =
                    slideInHorizontally(DefaultOffsetSpatialSpec) { fullWidth -> dir * (fullWidth / 22) } +
                        fadeIn(FastFloatEffectsSpec),
                initialContentExit =
                    slideOutHorizontally(DefaultOffsetSpatialSpec) { fullWidth -> -dir * (fullWidth / 22) } +
                        fadeOut(ExitFloatEffectsSpec),
                sizeTransform = null,
            )
        }
    }

    /**
     * Crisp vertical expand/collapse for inline sections, diffs, and details cards.
     */
    @Composable
    @ReadOnlyComposable
    fun expandEnter(
        expandFrom: Alignment.Vertical = Alignment.Top,
        reducedMotion: Boolean = LitHubTheme.reducedMotion,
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

    @Composable
    @ReadOnlyComposable
    fun collapseExit(
        shrinkTowards: Alignment.Vertical = Alignment.Top,
        reducedMotion: Boolean = LitHubTheme.reducedMotion,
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
     * Minimal fade enter/exit for chrome bars, badges, and subtle inline controls.
     */
    @Composable
    @ReadOnlyComposable
    fun fadeEnter(reducedMotion: Boolean = LitHubTheme.reducedMotion): EnterTransition =
        if (reducedMotion) {
            fadeIn(ReducedMotionFadeSpec)
        } else {
            fadeIn(FastFloatEffectsSpec)
        }

    @Composable
    @ReadOnlyComposable
    fun fadeExit(reducedMotion: Boolean = LitHubTheme.reducedMotion): ExitTransition =
        if (reducedMotion) {
            fadeOut(ReducedMotionFadeSpec)
        } else {
            fadeOut(ExitFloatEffectsSpec)
        }

    /**
     * Subtle scale + fade enter/exit for status dots and inline icon actions.
     */
    @Composable
    @ReadOnlyComposable
    fun scaleFadeEnter(
        initialScale: Float = 0f,
        reducedMotion: Boolean = LitHubTheme.reducedMotion,
    ): EnterTransition =
        if (reducedMotion) {
            fadeIn(ReducedMotionFadeSpec)
        } else {
            fadeIn(FastFloatEffectsSpec) +
                scaleIn(
                    initialScale = initialScale,
                    animationSpec = FastFloatSpatialSpec,
                )
        }

    @Composable
    @ReadOnlyComposable
    fun scaleFadeExit(
        targetScale: Float = 0f,
        reducedMotion: Boolean = LitHubTheme.reducedMotion,
    ): ExitTransition =
        if (reducedMotion) {
            fadeOut(ReducedMotionFadeSpec)
        } else {
            fadeOut(ExitFloatEffectsSpec) +
                scaleOut(
                    targetScale = targetScale,
                    animationSpec = FastFloatSpatialSpec,
                )
        }

    /**
     * Bottom navigation bar reveal/hide synchronized with detail navigation.
     */
    @Composable
    @ReadOnlyComposable
    fun bottomBarEnter(reducedMotion: Boolean = LitHubTheme.reducedMotion): EnterTransition =
        if (reducedMotion) {
            fadeIn(ReducedMotionFadeSpec)
        } else {
            slideInVertically(DefaultOffsetSpatialSpec) { it } + fadeIn(FastFloatEffectsSpec)
        }

    @Composable
    @ReadOnlyComposable
    fun bottomBarExit(reducedMotion: Boolean = LitHubTheme.reducedMotion): ExitTransition =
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
        reducedMotion: Boolean,
    ): ContentTransform {
        if (reducedMotion) {
            return ContentTransform(
                targetContentEnter = fadeIn(ReducedMotionFadeSpec),
                initialContentExit = if (fromTabsHost) ExitTransition.None else fadeOut(ReducedMotionFadeSpec),
                targetContentZIndex = 1f,
                sizeTransform = null,
            )
        }
        val enter =
            fadeIn(
                animationSpec =
                    tween(
                        durationMillis = ContainerTransformEnterDurationMs,
                        easing = EmphasizedDecelerateEasing,
                    ),
            )
        val exit =
            if (fromTabsHost) {
                ExitTransition.None
            } else {
                fadeOut(
                    animationSpec =
                        tween(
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
        reducedMotion: Boolean,
    ): ContentTransform {
        if (reducedMotion) {
            return ContentTransform(
                targetContentEnter = if (toTabsHost) EnterTransition.None else fadeIn(ReducedMotionFadeSpec),
                initialContentExit = fadeOut(ReducedMotionFadeSpec),
                targetContentZIndex = -1f,
                sizeTransform = null,
            )
        }
        val enter =
            if (toTabsHost) {
                EnterTransition.None
            } else {
                fadeIn(
                    animationSpec =
                        tween(
                            durationMillis = ContainerTransformExitDurationMs,
                            easing = EmphasizedEasing,
                        ),
                    initialAlpha = 0.92f,
                )
            }
        val exit =
            fadeOut(
                animationSpec =
                    tween(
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

    // --- Unified 1:1 Predictive Back Tokens (Android native style) ---
    val PredictiveBackScaleDelta = 0.08f
    val PredictiveBackShiftFraction = 0.04f
    val PredictiveBackCornerRadius: Dp = 16.dp
    val PredictiveBackShadowElevation: Dp = 4.dp
    val PredictiveBackScrimAlpha = 0.12f
    val PredictiveBackPivotLeftEdge = 0.85f
    val PredictiveBackPivotRightEdge = 0.15f
    val PredictiveBackDurationMs = 140

    /**
     * Unified 1:1 finger-tracked predictive back transition for Navigation 3.
     *
     * No longer slides horizontally off the side: keeps the exiting detail screen above the
     * revealed screen (`targetContentZIndex = -1f`) while [DetailScreenContainer] collapses it
     * 1:1 back toward its source element position via
     * [com.lithub.android.core.designsystem.component.litHubContainerTransformLayer].
     */
    fun predictivePopTransform(
        toTabsHost: Boolean,
        reducedMotion: Boolean,
    ): ContentTransform {
        val linearFloatSpec =
            tween<Float>(
                durationMillis = PredictiveBackDurationMs,
                easing = LinearEasing,
            )
        if (reducedMotion) {
            val exitFade =
                fadeOut(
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
        val exitTransition =
            fadeOut(
                animationSpec = linearFloatSpec,
                targetAlpha = 0.0f,
            )
        val enterTransition =
            if (toTabsHost) {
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

/**
 * Theme-aware [AnimatedContent] wrapper that captures [LitHubTheme.reducedMotion] in composition
 * and forwards it to [transitionSpec] so non-composable transition lambdas cannot silently omit it.
 */
@Composable
fun <S> LitHubAnimatedContent(
    targetState: S,
    modifier: Modifier = Modifier,
    transitionSpec: AnimatedContentTransitionScope<S>.(reducedMotion: Boolean) -> ContentTransform = { reducedMotion ->
        LitHubMotion.skeletonToContentTransform(reducedMotion = reducedMotion)
    },
    contentAlignment: Alignment = Alignment.TopStart,
    label: String = "LitHubAnimatedContent",
    contentKey: (targetState: S) -> Any? = { it },
    content: @Composable AnimatedContentScope.(targetState: S) -> Unit,
) {
    val reducedMotion = LitHubTheme.reducedMotion
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = { transitionSpec(reducedMotion) },
        contentAlignment = contentAlignment,
        label = label,
        contentKey = contentKey,
        content = content,
    )
}

/**
 * Theme-aware [AnimatedVisibility] wrapper that defaults to [LitHubMotion.expandEnter] and
 * [LitHubMotion.collapseExit], honoring [LitHubTheme.reducedMotion] automatically.
 */
@Composable
fun LitHubAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = LitHubMotion.expandEnter(),
    exit: ExitTransition = LitHubMotion.collapseExit(),
    label: String = "LitHubAnimatedVisibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
        label = label,
        content = content,
    )
}

/**
 * [ColumnScope] overload of [LitHubAnimatedVisibility] honoring [LitHubTheme.reducedMotion].
 */
@Composable
fun ColumnScope.LitHubAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = LitHubMotion.expandEnter(),
    exit: ExitTransition = LitHubMotion.collapseExit(),
    label: String = "LitHubAnimatedVisibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
        label = label,
        content = content,
    )
}

/**
 * [RowScope] overload of [LitHubAnimatedVisibility] honoring [LitHubTheme.reducedMotion].
 */
@Composable
fun RowScope.LitHubAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = LitHubMotion.expandEnter(),
    exit: ExitTransition = LitHubMotion.collapseExit(),
    label: String = "LitHubAnimatedVisibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
        label = label,
        content = content,
    )
}

/**
 * Scrolls this [LazyListState] to [index], jumping immediately when [reducedMotion] is enabled
 * and animating smoothly otherwise.
 */
suspend fun LazyListState.scrollToItemRespectingMotion(
    index: Int,
    reducedMotion: Boolean,
    scrollOffset: Int = 0,
) {
    if (reducedMotion) {
        scrollToItem(index = index, scrollOffset = scrollOffset)
    } else {
        animateScrollToItem(index = index, scrollOffset = scrollOffset)
    }
}

/**
 * Scrolls this [ScrollState] to [value], jumping immediately when [reducedMotion] is enabled
 * and animating smoothly otherwise.
 */
suspend fun ScrollState.scrollToRespectingMotion(
    value: Int,
    reducedMotion: Boolean,
) {
    if (reducedMotion) {
        scrollTo(value)
    } else {
        animateScrollTo(value)
    }
}

/**
 * Theme-aware [LazyItemScope.animateItem] wrapper that honors [LitHubTheme.reducedMotion].
 *
 * When [LitHubTheme.reducedMotion] is `true`, returns [modifier] unmodified with no placement or
 * fade animation. When `false`, delegates to [LazyItemScope.animateItem] using pre-allocated
 * [LitHubMotion.ListItemPlacementSpec] and [LitHubMotion.ListItemFadeSpec] defaults.
 */
@Composable
@ReadOnlyComposable
fun LazyItemScope.litHubAnimateItem(
    modifier: Modifier = Modifier,
    fadeInSpec: FiniteAnimationSpec<Float>? = LitHubMotion.ListItemFadeSpec,
    placementSpec: FiniteAnimationSpec<IntOffset>? = LitHubMotion.ListItemPlacementSpec,
    fadeOutSpec: FiniteAnimationSpec<Float>? = LitHubMotion.ListItemFadeSpec,
): Modifier =
    if (LitHubTheme.reducedMotion) {
        modifier
    } else {
        modifier.animateItem(
            fadeInSpec = fadeInSpec,
            placementSpec = placementSpec,
            fadeOutSpec = fadeOutSpec,
        )
    }
