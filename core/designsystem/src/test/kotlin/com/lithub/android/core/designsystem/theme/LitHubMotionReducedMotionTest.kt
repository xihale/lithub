package com.lithub.android.core.designsystem.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.TransformOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LitHubMotionReducedMotionTest {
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
        val normalEnter = LitHubMotion.expandEnter(expandFrom = Alignment.Top, reducedMotion = false)
        val reducedEnter = LitHubMotion.expandEnter(expandFrom = Alignment.Top, reducedMotion = true)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), reducedEnter)
        assertNotEquals(normalEnter, reducedEnter)

        val normalExit = LitHubMotion.collapseExit(shrinkTowards = Alignment.Bottom, reducedMotion = false)
        val reducedExit = LitHubMotion.collapseExit(shrinkTowards = Alignment.Bottom, reducedMotion = true)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), reducedExit)
        assertNotEquals(normalExit, reducedExit)
    }

    @Test
    fun `overlayEnter and overlayExit omit scale springs when reducedMotion is true`() {
        val normalEnter = LitHubMotion.overlayEnter(reducedMotion = false)
        val reducedEnter = LitHubMotion.overlayEnter(reducedMotion = true)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), reducedEnter)
        assertNotEquals(normalEnter, reducedEnter)

        val normalExit = LitHubMotion.overlayExit(reducedMotion = false)
        val reducedExit = LitHubMotion.overlayExit(reducedMotion = true)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), reducedExit)
        assertNotEquals(normalExit, reducedExit)
    }

    @Test
    fun `bottomBarEnter and bottomBarExit omit vertical slides when reducedMotion is true`() {
        val normalEnter = LitHubMotion.bottomBarEnter(reducedMotion = false)
        val reducedEnter = LitHubMotion.bottomBarEnter(reducedMotion = true)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), reducedEnter)
        assertNotEquals(normalEnter, reducedEnter)

        val normalExit = LitHubMotion.bottomBarExit(reducedMotion = false)
        val reducedExit = LitHubMotion.bottomBarExit(reducedMotion = true)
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
    fun `containerEnter and containerExit omit scale when reducedMotion is true`() {
        val origin = TransformOrigin(0.25f, 0.75f)
        val normalEnter = LitHubMotion.containerEnter(transformOrigin = origin, reducedMotion = false)
        val reducedEnter = LitHubMotion.containerEnter(transformOrigin = origin, reducedMotion = true)
        assertEquals(fadeIn(LitHubMotion.ReducedMotionFadeSpec), reducedEnter)
        assertNotEquals(normalEnter, reducedEnter)

        val normalExit = LitHubMotion.containerExit(transformOrigin = origin, reducedMotion = false)
        val reducedExit = LitHubMotion.containerExit(transformOrigin = origin, reducedMotion = true)
        assertEquals(fadeOut(LitHubMotion.ReducedMotionFadeSpec), reducedExit)
        assertNotEquals(normalExit, reducedExit)
    }

    @Test
    fun `predictivePopTransform honors reducedMotion parameter`() {
        val toTabsReduced =
            LitHubMotion.predictivePopTransform(
                isLeftEdge = true,
                toTabsHost = true,
                reducedMotion = true,
            )
        assertEquals(EnterTransition.None, toTabsReduced.targetContentEnter)
        assertEquals(-1f, toTabsReduced.targetContentZIndex, 0.0001f)

        val toDetailNormal =
            LitHubMotion.predictivePopTransform(
                isLeftEdge = false,
                toTabsHost = false,
                reducedMotion = false,
            )
        val toDetailReduced =
            LitHubMotion.predictivePopTransform(
                isLeftEdge = false,
                toTabsHost = false,
                reducedMotion = true,
            )
        assertNotEquals(toDetailNormal.targetContentEnter, toDetailReduced.targetContentEnter)
        assertEquals(-1f, toDetailReduced.targetContentZIndex, 0.0001f)
    }
}
