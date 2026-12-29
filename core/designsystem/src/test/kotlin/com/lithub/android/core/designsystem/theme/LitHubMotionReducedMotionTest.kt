package com.lithub.android.core.designsystem.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.lithub.android.core.designsystem.component.LitHubWavyProgressIndicator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LitHubMotionReducedMotionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `skeletonToContentTransform uses instant swap when reducedMotion is true`() {
        val normal = LitHubMotion.skeletonToContentTransform(reducedMotion = false)
        val reduced = LitHubMotion.skeletonToContentTransform(reducedMotion = true)

        assertEquals(EnterTransition.None, reduced.targetContentEnter)
        assertEquals(ExitTransition.None, reduced.initialContentExit)
        assertNotEquals(normal.targetContentEnter, reduced.targetContentEnter)
        assertNotEquals(normal.initialContentExit, reduced.initialContentExit)
    }

    @Test
    fun `tabSwitchTransform uses instant swap for all directions when reducedMotion is true`() {
        listOf(-1, 0, 1).forEach { direction ->
            val normal = LitHubMotion.tabSwitchTransform(direction = direction, reducedMotion = false)
            val reduced = LitHubMotion.tabSwitchTransform(direction = direction, reducedMotion = true)

            assertEquals(EnterTransition.None, reduced.targetContentEnter)
            assertEquals(ExitTransition.None, reduced.initialContentExit)
            assertNotEquals(normal.targetContentEnter, reduced.targetContentEnter)
            assertNotEquals(normal.initialContentExit, reduced.initialContentExit)
        }
    }

    @Test
    fun `expandEnter and collapseExit omit vertical springs when reducedMotion is true`() {
        lateinit var normalEnter: EnterTransition
        lateinit var reducedEnter: EnterTransition
        lateinit var normalExit: ExitTransition
        lateinit var reducedExit: ExitTransition

        composeRule.setContent {
            normalEnter = LitHubMotion.expandEnter(expandFrom = Alignment.Top, reducedMotion = false)
            reducedEnter = LitHubMotion.expandEnter(expandFrom = Alignment.Top, reducedMotion = true)
            normalExit = LitHubMotion.collapseExit(shrinkTowards = Alignment.Bottom, reducedMotion = false)
            reducedExit = LitHubMotion.collapseExit(shrinkTowards = Alignment.Bottom, reducedMotion = true)
        }
        composeRule.waitForIdle()

        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), reducedEnter)
        assertNotEquals(normalEnter, reducedEnter)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), reducedExit)
        assertNotEquals(normalExit, reducedExit)
    }

    @Test
    fun `bottomBarEnter and bottomBarExit omit vertical slides when reducedMotion is true`() {
        lateinit var normalEnter: EnterTransition
        lateinit var reducedEnter: EnterTransition
        lateinit var normalExit: ExitTransition
        lateinit var reducedExit: ExitTransition

        composeRule.setContent {
            normalEnter = LitHubMotion.bottomBarEnter(reducedMotion = false)
            reducedEnter = LitHubMotion.bottomBarEnter(reducedMotion = true)
            normalExit = LitHubMotion.bottomBarExit(reducedMotion = false)
            reducedExit = LitHubMotion.bottomBarExit(reducedMotion = true)
        }
        composeRule.waitForIdle()

        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), reducedEnter)
        assertNotEquals(normalEnter, reducedEnter)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), reducedExit)
        assertNotEquals(normalExit, reducedExit)
    }

    @Test
    fun `screenPushTransform uses minimal fade and preserves zIndex and tabsHost exit`() {
        val fromTabsReduced = LitHubMotion.screenPushTransform(fromTabsHost = true, reducedMotion = true)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), fromTabsReduced.targetContentEnter)
        assertEquals(ExitTransition.None, fromTabsReduced.initialContentExit)
        assertEquals(1f, fromTabsReduced.targetContentZIndex, 0.0001f)

        val detailToDetailNormal = LitHubMotion.screenPushTransform(fromTabsHost = false, reducedMotion = false)
        val detailToDetailReduced = LitHubMotion.screenPushTransform(fromTabsHost = false, reducedMotion = true)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), detailToDetailReduced.targetContentEnter)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), detailToDetailReduced.initialContentExit)
        assertEquals(1f, detailToDetailReduced.targetContentZIndex, 0.0001f)
        assertNotEquals(detailToDetailNormal.targetContentEnter, detailToDetailReduced.targetContentEnter)
    }

    @Test
    fun `screenPopTransform uses minimal fade and preserves zIndex and tabsHost enter`() {
        val toTabsReduced = LitHubMotion.screenPopTransform(toTabsHost = true, reducedMotion = true)
        assertEquals(EnterTransition.None, toTabsReduced.targetContentEnter)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), toTabsReduced.initialContentExit)
        assertEquals(-1f, toTabsReduced.targetContentZIndex, 0.0001f)

        val detailToDetailNormal = LitHubMotion.screenPopTransform(toTabsHost = false, reducedMotion = false)
        val detailToDetailReduced = LitHubMotion.screenPopTransform(toTabsHost = false, reducedMotion = true)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), detailToDetailReduced.targetContentEnter)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), detailToDetailReduced.initialContentExit)
        assertEquals(-1f, detailToDetailReduced.targetContentZIndex, 0.0001f)
        assertNotEquals(detailToDetailNormal.initialContentExit, detailToDetailReduced.initialContentExit)
    }

    @Test
    fun `predictivePopTransform honors reducedMotion parameter`() {
        val toTabsReduced =
            LitHubMotion.predictivePopTransform(
                toTabsHost = true,
                reducedMotion = true,
            )
        assertEquals(EnterTransition.None, toTabsReduced.targetContentEnter)
        assertEquals(-1f, toTabsReduced.targetContentZIndex, 0.0001f)

        val toDetailNormal =
            LitHubMotion.predictivePopTransform(
                toTabsHost = false,
                reducedMotion = false,
            )
        val toDetailReduced =
            LitHubMotion.predictivePopTransform(
                toTabsHost = false,
                reducedMotion = true,
            )
        assertNotEquals(toDetailNormal.targetContentEnter, toDetailReduced.targetContentEnter)
        assertEquals(-1f, toDetailReduced.targetContentZIndex, 0.0001f)
    }

    @Test
    fun `composable visibility helpers default to LocalReducedMotion`() {
        lateinit var defaultNormalExpand: EnterTransition
        lateinit var defaultReducedExpand: EnterTransition
        lateinit var defaultReducedCollapse: ExitTransition
        lateinit var defaultReducedBottomEnter: EnterTransition
        lateinit var defaultReducedBottomExit: ExitTransition
        lateinit var defaultReducedFadeEnter: EnterTransition
        lateinit var defaultReducedFadeExit: ExitTransition
        lateinit var defaultReducedScaleFadeEnter: EnterTransition
        lateinit var defaultReducedScaleFadeExit: ExitTransition

        composeRule.setContent {
            CompositionLocalProvider(LocalReducedMotion provides false) {
                defaultNormalExpand = LitHubMotion.expandEnter()
            }
            CompositionLocalProvider(LocalReducedMotion provides true) {
                defaultReducedExpand = LitHubMotion.expandEnter()
                defaultReducedCollapse = LitHubMotion.collapseExit()
                defaultReducedBottomEnter = LitHubMotion.bottomBarEnter()
                defaultReducedBottomExit = LitHubMotion.bottomBarExit()
                defaultReducedFadeEnter = LitHubMotion.fadeEnter()
                defaultReducedFadeExit = LitHubMotion.fadeExit()
                defaultReducedScaleFadeEnter = LitHubMotion.scaleFadeEnter()
                defaultReducedScaleFadeExit = LitHubMotion.scaleFadeExit()
            }
        }
        composeRule.waitForIdle()

        assertNotEquals(defaultNormalExpand, defaultReducedExpand)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), defaultReducedExpand)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), defaultReducedCollapse)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), defaultReducedBottomEnter)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), defaultReducedBottomExit)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), defaultReducedFadeEnter)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), defaultReducedFadeExit)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), defaultReducedScaleFadeEnter)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), defaultReducedScaleFadeExit)
    }

    @Test
    fun `theme-aware specs and MaterialTheme motionScheme return snap when reducedMotion is true`() {
        lateinit var normalColorSpec: FiniteAnimationSpec<Color>
        lateinit var reducedColorSpec: FiniteAnimationSpec<Color>
        lateinit var reducedSpatialSpec: FiniteAnimationSpec<Float>
        lateinit var reducedEffectsSpec: FiniteAnimationSpec<Float>
        lateinit var reducedPressSpec: FiniteAnimationSpec<Float>
        lateinit var reducedCustomSpec: FiniteAnimationSpec<Float>
        lateinit var schemeFastEffects: FiniteAnimationSpec<Color>
        lateinit var schemeFastSpatial: FiniteAnimationSpec<Float>

        composeRule.setContent {
            LitHubTheme(reducedMotion = false) {
                normalColorSpec = LitHubMotion.colorSpec()
            }
            LitHubTheme(reducedMotion = true) {
                reducedColorSpec = LitHubMotion.colorSpec()
                reducedSpatialSpec = LitHubMotion.spatialSpec(fast = true)
                reducedEffectsSpec = LitHubMotion.effectsSpec(fast = true)
                reducedPressSpec = LitHubMotion.pressScaleSpec()
                reducedCustomSpec = LitHubMotion.specOrSnap(tween(durationMillis = 360))
                schemeFastEffects = MaterialTheme.motionScheme.fastEffectsSpec()
                schemeFastSpatial = MaterialTheme.motionScheme.fastSpatialSpec()
            }
        }
        composeRule.waitForIdle()

        assertFalse(normalColorSpec is SnapSpec)
        assertTrue(reducedColorSpec is SnapSpec)
        assertTrue(reducedSpatialSpec is SnapSpec)
        assertTrue(reducedEffectsSpec is SnapSpec)
        assertTrue(reducedPressSpec is SnapSpec)
        assertTrue(reducedCustomSpec is SnapSpec)
        assertTrue(schemeFastEffects is SnapSpec)
        assertTrue(schemeFastSpatial is SnapSpec)
    }

    @Test
    fun `LitHubAnimatedContent captures LocalReducedMotion`() {
        var capturedTransform: ContentTransform? = null
        var state by mutableStateOf("first")

        composeRule.setContent {
            CompositionLocalProvider(LocalReducedMotion provides true) {
                LitHubAnimatedContent(
                    targetState = state,
                    transitionSpec = { reducedMotion ->
                        LitHubMotion.tabSwitchTransform(direction = 1, reducedMotion = reducedMotion).also {
                            capturedTransform = it
                        }
                    },
                ) { value ->
                    Text(value)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { state = "second" }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("second").assertExists()
        assertEquals(EnterTransition.None, capturedTransform?.targetContentEnter)
        assertEquals(ExitTransition.None, capturedTransform?.initialContentExit)
    }

    @Test
    fun `LitHubAnimatedVisibility renders top-level, ColumnScope, and RowScope overloads under reducedMotion`() {
        var visible by mutableStateOf(false)

        composeRule.setContent {
            CompositionLocalProvider(LocalReducedMotion provides true) {
                LitHubAnimatedVisibility(visible = visible) {
                    Text("top-level-visible")
                }
                Column {
                    LitHubAnimatedVisibility(visible = visible) {
                        Text("column-visible")
                    }
                }
                Row {
                    LitHubAnimatedVisibility(visible = visible) {
                        Text("row-visible")
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("top-level-visible").assertDoesNotExist()
        composeRule.onNodeWithText("column-visible").assertDoesNotExist()
        composeRule.onNodeWithText("row-visible").assertDoesNotExist()

        composeRule.runOnIdle { visible = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("top-level-visible").assertExists()
        composeRule.onNodeWithText("column-visible").assertExists()
        composeRule.onNodeWithText("row-visible").assertExists()
    }

    @Test
    fun `scrollToItemRespectingMotion scrolls LazyListState for both reducedMotion true and false`() {
        lateinit var listState: LazyListState
        lateinit var scope: CoroutineScope

        composeRule.setContent {
            listState = rememberLazyListState()
            scope = rememberCoroutineScope()
            LazyColumn(
                state = listState,
                modifier = Modifier.height(100.dp),
            ) {
                items(30) { index ->
                    Text(
                        text = "Item $index",
                        modifier = Modifier.height(40.dp),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            scope.launch {
                listState.scrollToItemRespectingMotion(index = 12, reducedMotion = true)
            }
        }
        composeRule.waitForIdle()
        assertEquals(12, listState.firstVisibleItemIndex)

        composeRule.runOnIdle {
            scope.launch {
                listState.scrollToItemRespectingMotion(index = 2, reducedMotion = false)
            }
        }
        composeRule.waitForIdle()
        assertEquals(2, listState.firstVisibleItemIndex)
    }

    @Test
    fun `scrollToRespectingMotion scrolls ScrollState for both reducedMotion true and false`() {
        lateinit var scrollState: androidx.compose.foundation.ScrollState
        lateinit var scope: CoroutineScope

        composeRule.setContent {
            scrollState = rememberScrollState()
            scope = rememberCoroutineScope()
            Column(
                modifier =
                    Modifier
                        .height(100.dp)
                        .width(100.dp)
                        .verticalScroll(scrollState),
            ) {
                repeat(20) {
                    Box(modifier = Modifier.height(40.dp))
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue(scrollState.maxValue > 0)

        composeRule.runOnIdle {
            scope.launch {
                scrollState.scrollToRespectingMotion(value = scrollState.maxValue, reducedMotion = true)
            }
        }
        composeRule.waitForIdle()
        assertEquals(scrollState.maxValue, scrollState.value)

        composeRule.runOnIdle {
            scope.launch {
                scrollState.scrollToRespectingMotion(value = 0, reducedMotion = false)
            }
        }
        composeRule.waitForIdle()
        assertEquals(0, scrollState.value)
    }

    @Test
    fun `litHubAnimateItem skips animateItem under reducedMotion and applies LitHubMotion specs otherwise`() {
        val baseModifier = Modifier.width(42.dp)
        lateinit var reducedModifier: Modifier
        lateinit var normalDefaultModifier: Modifier
        lateinit var normalNoFadeInModifier: Modifier

        composeRule.setContent {
            Column {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    LazyColumn(modifier = Modifier.height(60.dp)) {
                        item {
                            reducedModifier = litHubAnimateItem(modifier = baseModifier)
                            Text("reduced-item", modifier = reducedModifier)
                        }
                    }
                }
                CompositionLocalProvider(LocalReducedMotion provides false) {
                    LazyColumn(modifier = Modifier.height(60.dp)) {
                        item {
                            normalDefaultModifier = litHubAnimateItem(modifier = baseModifier)
                            normalNoFadeInModifier = litHubAnimateItem(modifier = baseModifier, fadeInSpec = null)
                            Text("normal-item", modifier = normalDefaultModifier)
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        assertSame(baseModifier, reducedModifier)
        assertNotEquals(baseModifier, normalDefaultModifier)
        assertNotEquals(baseModifier, normalNoFadeInModifier)
        assertNotEquals(normalDefaultModifier, normalNoFadeInModifier)
    }

    @Test
    fun `LitHubWavyProgressIndicator renders static bar under reducedMotion and wavy indicator otherwise`() {
        composeRule.setContent {
            Column {
                LitHubTheme(reducedMotion = true) {
                    LitHubWavyProgressIndicator(
                        modifier =
                            Modifier
                                .width(200.dp)
                                .testTag("reduced-progress"),
                    )
                }
                LitHubTheme(reducedMotion = false) {
                    LitHubWavyProgressIndicator(
                        modifier =
                            Modifier
                                .width(200.dp)
                                .testTag("normal-progress"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val reducedNode = composeRule.onNodeWithTag("reduced-progress")
        val normalNode = composeRule.onNodeWithTag("normal-progress")
        reducedNode.assertExists()
        normalNode.assertExists()
        reducedNode.assert(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
        normalNode.assert(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))

        val reducedHeight: Dp = reducedNode.getUnclippedBoundsInRoot().height
        val normalHeight: Dp = normalNode.getUnclippedBoundsInRoot().height
        assertEquals(4.dp.value, reducedHeight.value, 0.5f)
        assertTrue(
            "Expected wavy progress indicator height ($normalHeight) to exceed static bar ($reducedHeight)",
            normalHeight > reducedHeight,
        )
    }
}
