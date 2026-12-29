package com.lithub.android.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZenScrollChromeStateTest {
    @Test
    fun `onPostFling snaps directly to expanded target when reducedMotion is true`() =
        runBlocking {
            val state =
                ZenScrollChromeState(
                    initialEnabled = true,
                    initialReducedMotion = true,
                )
            state.updateHeightLimit(100f)

            // Collapse 30% (< 50% threshold -> should settle to 0f).
            state.nestedScrollConnection.onPreScroll(
                available = Offset(0f, -30f),
                source = NestedScrollSource.UserInput,
            )
            assertEquals(-30f, state.heightOffsetPx, 0.001f)

            // Without a MonotonicFrameClock in runBlocking, Animatable.animateTo would throw.
            // Succeeding here proves onPostFling snapped directly without running animateTo.
            val consumedVelocity =
                state.nestedScrollConnection.onPostFling(
                    consumed = Velocity.Zero,
                    available = Velocity.Zero,
                )

            assertEquals(Velocity.Zero, consumedVelocity)
            assertEquals(0f, state.heightOffsetPx, 0.001f)
            assertTrue(state.isChromeVisible)
        }

    @Test
    fun `onPostFling snaps directly to collapsed target when reducedMotion is true`() =
        runBlocking {
            val state =
                ZenScrollChromeState(
                    initialEnabled = true,
                    initialReducedMotion = true,
                )
            state.updateHeightLimit(100f)

            // Collapse 70% (>= 50% threshold -> should settle to -100f).
            state.nestedScrollConnection.onPreScroll(
                available = Offset(0f, -70f),
                source = NestedScrollSource.UserInput,
            )
            assertEquals(-70f, state.heightOffsetPx, 0.001f)

            state.nestedScrollConnection.onPostFling(
                consumed = Velocity.Zero,
                available = Velocity.Zero,
            )

            assertEquals(-100f, state.heightOffsetPx, 0.001f)
            assertFalse(state.isChromeVisible)
        }

    @Test
    fun `updateReducedMotion dynamically enables direct snap on postFling`() =
        runBlocking {
            val state =
                ZenScrollChromeState(
                    initialEnabled = true,
                    initialReducedMotion = false,
                )
            state.updateHeightLimit(120f)
            state.nestedScrollConnection.onPreScroll(
                available = Offset(0f, -80f),
                source = NestedScrollSource.UserInput,
            )

            state.updateReducedMotion(true)
            assertTrue(state.reducedMotion)

            state.nestedScrollConnection.onPostFling(
                consumed = Velocity.Zero,
                available = Velocity.Zero,
            )

            assertEquals(-120f, state.heightOffsetPx, 0.001f)
        }

    @Test
    fun `reduced motion postFling snaps directly to expanded when less than half collapsed`() =
        runBlocking {
            val state =
                ZenScrollChromeState(
                    initialEnabled = true,
                    initialReducedMotion = true,
                )
            state.updateHeightLimit(100f)

            // Collapse 30px (< 50%)
            state.nestedScrollConnection.onPreScroll(
                available = Offset(0f, -30f),
                source = NestedScrollSource.UserInput,
            )
            assertEquals(-30f, state.heightOffsetPx, 0.001f)
            assertTrue(state.isChromeVisible)

            val consumed = state.nestedScrollConnection.onPostFling(Velocity.Zero, Velocity.Zero)
            assertEquals(Velocity.Zero, consumed)
            assertEquals(0f, state.heightOffsetPx, 0.001f)
            assertTrue(state.isChromeVisible)
        }

    @Test
    fun `reduced motion postFling snaps directly to hidden when half or more collapsed`() =
        runBlocking {
            val state =
                ZenScrollChromeState(
                    initialEnabled = true,
                    initialReducedMotion = true,
                )
            state.updateHeightLimit(100f)

            // Collapse 60px (>= 50%)
            state.nestedScrollConnection.onPreScroll(
                available = Offset(0f, -60f),
                source = NestedScrollSource.UserInput,
            )
            assertEquals(-60f, state.heightOffsetPx, 0.001f)
            assertFalse(state.isChromeVisible)

            val consumed = state.nestedScrollConnection.onPostFling(Velocity.Zero, Velocity.Zero)
            assertEquals(Velocity.Zero, consumed)
            assertEquals(-100f, state.heightOffsetPx, 0.001f)
            assertFalse(state.isChromeVisible)
        }

    @Test
    fun `updateReducedMotion enables direct snapping on subsequent postFling`() =
        runBlocking {
            val state =
                ZenScrollChromeState(
                    initialEnabled = true,
                    initialReducedMotion = false,
                )
            state.updateHeightLimit(120f)
            state.updateReducedMotion(true)
            assertTrue(state.reducedMotion)

            state.nestedScrollConnection.onPreScroll(
                available = Offset(0f, -60f), // exactly 50% -> snaps to -120f
                source = NestedScrollSource.UserInput,
            )
            state.nestedScrollConnection.onPostFling(Velocity.Zero, Velocity.Zero)
            assertEquals(-120f, state.heightOffsetPx, 0.001f)
        }

    @Test
    fun `postFling is a no-op when disabled or already settled`() =
        runBlocking {
            val state =
                ZenScrollChromeState(
                    initialEnabled = false,
                    initialReducedMotion = true,
                )
            state.updateHeightLimit(100f)
            state.nestedScrollConnection.onPostFling(Velocity.Zero, Velocity.Zero)
            assertEquals(0f, state.heightOffsetPx, 0.001f)
        }

    @Test
    fun `onPreScroll ignores drag when canScroll is false`() {
        val state =
            ZenScrollChromeState(
                initialEnabled = true,
                initialReducedMotion = true,
            )
        state.updateHeightLimit(100f)
        state.canScroll = false

        val consumed =
            state.nestedScrollConnection.onPreScroll(
                available = Offset(0f, -80f),
                source = NestedScrollSource.UserInput,
            )

        assertEquals(Offset.Zero, consumed)
        assertEquals(0f, state.heightOffsetPx, 0.001f)
        assertTrue(state.isChromeVisible)
    }

    @Test
    fun `show and disabling Zen mode restore collapsed header offset to zero`() {
        val state =
            ZenScrollChromeState(
                initialEnabled = true,
                initialReducedMotion = true,
            )
        state.updateHeightLimit(100f)
        state.hide()
        assertEquals(-100f, state.heightOffsetPx, 0.001f)
        assertFalse(state.isChromeVisible)

        state.show()
        assertEquals(0f, state.heightOffsetPx, 0.001f)
        assertTrue(state.isChromeVisible)

        state.hide()
        assertFalse(state.isChromeVisible)
        state.updateEnabled(false)
        assertEquals(0f, state.heightOffsetPx, 0.001f)
        assertTrue(state.isChromeVisible)
    }
}
