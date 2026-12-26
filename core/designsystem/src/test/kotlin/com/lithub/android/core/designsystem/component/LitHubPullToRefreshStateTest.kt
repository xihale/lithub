package com.lithub.android.core.designsystem.component

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubPullToRefreshStateTest {
    private fun newState() =
        LitHubPullToRefreshState(
            thresholdPx = 200f,
            maxPullPx = 290f,
            refreshingOffsetPx = 140f,
        )

    @Test
    fun `pull delta updates offset synchronously and clamps to maxPullPx`() {
        val state = newState()
        assertEquals(120f, state.onPullDelta(120f), 0.001f)
        assertEquals(60f, state.offsetPx, 0.001f)

        assertEquals(1000f, state.onPullDelta(1000f), 0.001f)
        assertEquals(290f, state.offsetPx, 0.001f)
    }

    @Test
    fun `drag up consumes only active pull offset`() {
        val state = newState()
        state.onPullDelta(160f) // offsetPx = 80f

        assertEquals(-50f, state.onDragUp(-50f), 0.001f)
        assertEquals(30f, state.offsetPx, 0.001f)

        assertEquals(-30f, state.onDragUp(-100f), 0.001f)
        assertEquals(0f, state.offsetPx, 0.001f)
        assertEquals(0f, state.onDragUp(-20f), 0.001f)
    }

    @Test
    fun `release without active pull preserves native fling velocity`() {
        val state = newState()
        var refreshed = false
        var settledTo: Float? = null

        val consumed =
            state.resolveRelease(
                availableVelocityY = 3500f,
                onRefresh = { refreshed = true },
                onSettleTo = { settledTo = it },
            )

        assertEquals(0f, consumed, 0.001f)
        assertFalse(refreshed)
        assertEquals(null, settledTo)
    }

    @Test
    fun `release below threshold consumes downward velocity and settles to zero without refresh`() {
        val state = newState()
        state.onPullDelta(120f) // offsetPx = 60f (< 200f)
        var refreshed = false
        var settledTo: Float? = null

        val consumed =
            state.resolveRelease(
                availableVelocityY = 4200f,
                onRefresh = { refreshed = true },
                onSettleTo = { settledTo = it },
            )

        assertEquals(4200f, consumed, 0.001f)
        assertFalse(refreshed)
        assertEquals(0f, settledTo)
    }

    @Test
    fun `release at or above threshold triggers refresh and consumes downward velocity`() {
        val state = newState()
        state.onPullDelta(420f) // offsetPx = 210f (>= 200f)
        var refreshed = false
        var settledTo: Float? = null

        val consumed =
            state.resolveRelease(
                availableVelocityY = 3800f,
                onRefresh = { refreshed = true },
                onSettleTo = { settledTo = it },
            )

        assertEquals(3800f, consumed, 0.001f)
        assertTrue(refreshed)
        assertEquals(140f, settledTo)
    }

    @Test
    fun `release with negative velocity never consumes upward scroll velocity`() {
        val state = newState()
        state.onPullDelta(100f)
        var settledTo: Float? = null

        val consumed =
            state.resolveRelease(
                availableVelocityY = -1200f,
                onRefresh = {},
                onSettleTo = { settledTo = it },
            )

        assertEquals(0f, consumed, 0.001f)
        assertEquals(0f, settledTo)
    }

    @Test
    fun `reduced motion animateTo snaps offset immediately`() {
        val state = newState()
        val scope = CoroutineScope(Dispatchers.Unconfined)

        state.animateTo(targetPx = 140f, scope = scope, reducedMotion = true)
        assertEquals(140f, state.offsetPx, 0.001f)

        state.animateTo(targetPx = 0f, scope = scope, reducedMotion = true)
        assertEquals(0f, state.offsetPx, 0.001f)
    }

    @Test
    fun `threshold callback fires once per crossing and resets on drag below threshold or release`() {
        val state = newState()
        var crossings = 0

        // Pull below threshold: no crossing
        state.onPullDelta(200f) { crossings++ } // offsetPx = 100f
        assertEquals(0, crossings)

        // Cross threshold: fires once
        state.onPullDelta(220f) { crossings++ } // offsetPx = 210f (>= 200f)
        assertEquals(1, crossings)

        // Continue pulling above threshold: does not fire again
        state.onPullDelta(100f) { crossings++ } // offsetPx = 260f
        assertEquals(1, crossings)

        // Drag back below threshold: resets latch
        state.onDragUp(-80f) // offsetPx = 180f (< 200f)
        state.onPullDelta(80f) { crossings++ } // offsetPx = 220f (>= 200f)
        assertEquals(2, crossings)

        // Release resets latch for subsequent pull gesture
        state.resolveRelease(
            availableVelocityY = 0f,
            onRefresh = {},
            onSettleTo = {},
        )
        state.onDragUp(-220f) // offsetPx = 0f
        state.onPullDelta(420f) { crossings++ } // offsetPx = 210f (>= 200f)
        assertEquals(3, crossings)
    }
}
