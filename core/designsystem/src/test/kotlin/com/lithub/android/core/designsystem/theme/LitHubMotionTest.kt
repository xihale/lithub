package com.lithub.android.core.designsystem.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LitHubMotionTest {

    private val expectedReducedEnter = fadeIn(LitHubMotion.FastFloatEffectsSpec)
    private val expectedReducedExit = fadeOut(LitHubMotion.ExitFloatEffectsSpec)

    @Test
    fun `tabSwitchTransform falls back to fade-only crossfade when reducedMotion is true`() {
        for (direction in listOf(-1, 0, 1)) {
            val reduced = LitHubMotion.tabSwitchTransform(direction = direction, reducedMotion = true)
            val full = LitHubMotion.tabSwitchTransform(direction = direction, reducedMotion = false)

            assertEquals(expectedReducedEnter, reduced.targetContentEnter)
            assertEquals(expectedReducedExit, reduced.initialContentExit)
            assertNotEquals(full.targetContentEnter, reduced.targetContentEnter)
        }
    }

    @Test
    fun `expandEnter and collapseExit omit vertical spatial animation when reducedMotion is true`() {
        assertEquals(expectedReducedEnter, LitHubMotion.expandEnter(reducedMotion = true))
        assertEquals(expectedReducedExit, LitHubMotion.collapseExit(reducedMotion = true))
        assertNotEquals(LitHubMotion.expandEnter(reducedMotion = false), LitHubMotion.expandEnter(reducedMotion = true))
        assertNotEquals(LitHubMotion.collapseExit(reducedMotion = false), LitHubMotion.collapseExit(reducedMotion = true))
    }

    @Test
    fun `overlay and container transitions omit scale when reducedMotion is true`() {
        assertEquals(expectedReducedEnter, LitHubMotion.overlayEnter(reducedMotion = true))
        assertEquals(expectedReducedExit, LitHubMotion.overlayExit(reducedMotion = true))
        assertNotEquals(LitHubMotion.overlayEnter(reducedMotion = false), LitHubMotion.overlayEnter(reducedMotion = true))
        assertNotEquals(LitHubMotion.overlayExit(reducedMotion = false), LitHubMotion.overlayExit(reducedMotion = true))

        assertEquals(expectedReducedEnter, LitHubMotion.containerEnter(reducedMotion = true))
        assertEquals(expectedReducedExit, LitHubMotion.containerExit(reducedMotion = true))
        assertNotEquals(LitHubMotion.containerEnter(reducedMotion = false), LitHubMotion.containerEnter(reducedMotion = true))
        assertNotEquals(LitHubMotion.containerExit(reducedMotion = false), LitHubMotion.containerExit(reducedMotion = true))
    }

    @Test
    fun `bottomBar transitions omit vertical slide when reducedMotion is true`() {
        assertEquals(expectedReducedEnter, LitHubMotion.bottomBarEnter(reducedMotion = true))
        assertEquals(expectedReducedExit, LitHubMotion.bottomBarExit(reducedMotion = true))
        assertNotEquals(LitHubMotion.bottomBarEnter(reducedMotion = false), LitHubMotion.bottomBarEnter(reducedMotion = true))
        assertNotEquals(LitHubMotion.bottomBarExit(reducedMotion = false), LitHubMotion.bottomBarExit(reducedMotion = true))
    }

    @Test
    fun `skeletonToContentTransform and screenPushPop use minimal crossfade when reducedMotion is true`() {
        val skeleton = LitHubMotion.skeletonToContentTransform(reducedMotion = true)
        assertEquals(expectedReducedEnter, skeleton.targetContentEnter)
        assertEquals(expectedReducedExit, skeleton.initialContentExit)

        val pushFromTabs = LitHubMotion.screenPushTransform(fromTabsHost = true, reducedMotion = true)
        assertEquals(expectedReducedEnter, pushFromTabs.targetContentEnter)
        assertEquals(ExitTransition.None, pushFromTabs.initialContentExit)
        assertEquals(1f, pushFromTabs.targetContentZIndex, 0.001f)

        val pushNested = LitHubMotion.screenPushTransform(fromTabsHost = false, reducedMotion = true)
        assertEquals(expectedReducedEnter, pushNested.targetContentEnter)
        assertEquals(expectedReducedExit, pushNested.initialContentExit)

        val popToTabs = LitHubMotion.screenPopTransform(toTabsHost = true, reducedMotion = true)
        assertEquals(EnterTransition.None, popToTabs.targetContentEnter)
        assertEquals(expectedReducedExit, popToTabs.initialContentExit)
        assertEquals(-1f, popToTabs.targetContentZIndex, 0.001f)

        val popNested = LitHubMotion.screenPopTransform(toTabsHost = false, reducedMotion = true)
        assertEquals(expectedReducedEnter, popNested.targetContentEnter)
        assertEquals(expectedReducedExit, popNested.initialContentExit)
    }
}
