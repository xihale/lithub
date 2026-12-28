package com.lithub.android.feature.pr

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class Pan2dPullToRefreshBridgeTest {
    private class RecordingCallbacks(
        var listScrollOffsetY: Float = 0f,
        var isRefreshing: Boolean = false,
    ) : Pan2dPullToRefreshCallbacks {
        var horizontalScrollTotal: Float = 0f
        var pullOffsetPx: Float = 0f
        var preScrollCalls: Int = 0
        var postScrollCalls: Int = 0
        var preFlingCalls: Int = 0
        var lastPreFlingVelocity: Velocity? = null

        override fun scrollHorizontal(delta: Float): Float {
            horizontalScrollTotal += delta
            return delta
        }

        override fun scrollVertical(delta: Float): Float {
            val next = (listScrollOffsetY + delta).coerceAtLeast(0f)
            val consumed = next - listScrollOffsetY
            listScrollOffsetY = next
            return consumed
        }

        override fun dispatchPreScroll(
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            preScrollCalls++
            val isEligibleSource = source == NestedScrollSource.UserInput && !isRefreshing
            val hasCollapsiblePull = available.y < 0f && pullOffsetPx > 0f
            if (!isEligibleSource || !hasCollapsiblePull) {
                return Offset.Zero
            }
            val consumed = available.y.coerceAtLeast(-pullOffsetPx)
            pullOffsetPx = (pullOffsetPx + consumed).coerceAtLeast(0f)
            return Offset(0f, consumed)
        }

        override fun dispatchPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            postScrollCalls++
            if (source != NestedScrollSource.UserInput || available.y <= 0f || isRefreshing) {
                return Offset.Zero
            }
            pullOffsetPx += available.y * 0.5f
            return Offset(0f, available.y)
        }

        override suspend fun dispatchPreFling(available: Velocity): Velocity {
            preFlingCalls++
            lastPreFlingVelocity = available
            val consumedY = if (pullOffsetPx > 0f && !isRefreshing) available.y.coerceAtLeast(0f) else 0f
            pullOffsetPx = 0f
            return Velocity(0f, consumedY)
        }
    }

    @Test
    fun verticalPullAtTop_dispatchesPostScroll_andReleasesEvenWithZeroVelocity() =
        runTest {
            val callbacks = RecordingCallbacks(listScrollOffsetY = 0f)
            val bridge = Pan2dPullToRefreshBridge(callbacks)

            bridge.onDrag(
                drag = Offset(0f, 40f),
                totalDrag = Offset(0f, 40f),
                isSelectingRange = false,
            )

            assertTrue(bridge.isPullToRefreshActive)
            assertEquals(1, callbacks.postScrollCalls)
            assertEquals(20f, callbacks.pullOffsetPx, 0.01f)
            assertEquals(0f, callbacks.horizontalScrollTotal, 0.01f)

            val consumedVelocity = bridge.onRelease(Velocity.Zero)

            assertFalse(bridge.isPullToRefreshActive)
            assertEquals(1, callbacks.preFlingCalls)
            assertEquals(Velocity.Zero, callbacks.lastPreFlingVelocity)
            assertEquals(Velocity.Zero, consumedVelocity)
        }

    @Test
    fun horizontalAndDiagonalPanAtTop_doesNotTriggerPullToRefresh() =
        runTest {
            val callbacks = RecordingCallbacks(listScrollOffsetY = 0f)
            val bridge = Pan2dPullToRefreshBridge(callbacks)

            // Horizontal pan
            bridge.onDrag(
                drag = Offset(30f, 5f),
                totalDrag = Offset(30f, 5f),
                isSelectingRange = false,
            )
            // Diagonal pan that stays horizontally dominated overall
            bridge.onDrag(
                drag = Offset(10f, 12f),
                totalDrag = Offset(40f, 17f),
                isSelectingRange = false,
            )

            assertFalse(bridge.isPullToRefreshActive)
            assertEquals(0, callbacks.postScrollCalls)
            assertEquals(0f, callbacks.pullOffsetPx, 0.01f)
            assertEquals(-40f, callbacks.horizontalScrollTotal, 0.01f)

            bridge.onRelease(Velocity(200f, 100f))
            assertEquals(0, callbacks.preFlingCalls)
        }

    @Test
    fun verticalDragPastTop_isConsumedByListWithoutPullToRefresh() {
        val callbacks = RecordingCallbacks(listScrollOffsetY = 100f)
        val bridge = Pan2dPullToRefreshBridge(callbacks)

        bridge.onDrag(
            drag = Offset(0f, 40f),
            totalDrag = Offset(0f, 40f),
            isSelectingRange = false,
        )

        assertFalse(bridge.isPullToRefreshActive)
        assertEquals(0, callbacks.postScrollCalls)
        assertEquals(60f, callbacks.listScrollOffsetY, 0.01f)
    }

    @Test
    fun upwardReversalDuringActivePull_cancelsPullCleanlyAndResumesListScroll() {
        val callbacks = RecordingCallbacks(listScrollOffsetY = 0f)
        val bridge = Pan2dPullToRefreshBridge(callbacks)

        // Pull down 20px -> pullOffsetPx = 10f
        bridge.onDrag(
            drag = Offset(0f, 20f),
            totalDrag = Offset(0f, 20f),
            isSelectingRange = false,
        )
        assertTrue(bridge.isPullToRefreshActive)
        assertEquals(10f, callbacks.pullOffsetPx, 0.01f)

        // Reverse upward 4px -> collapses pullOffsetPx to 6f without scrolling list
        bridge.onDrag(
            drag = Offset(0f, -4f),
            totalDrag = Offset(0f, 16f),
            isSelectingRange = false,
        )
        assertTrue(bridge.isPullToRefreshActive)
        assertEquals(6f, callbacks.pullOffsetPx, 0.01f)
        assertEquals(0f, callbacks.listScrollOffsetY, 0.01f)

        // Reverse upward 16px -> collapses remaining 6f and scrolls list down by 10f
        bridge.onDrag(
            drag = Offset(0f, -16f),
            totalDrag = Offset(0f, 0f),
            isSelectingRange = false,
        )
        assertFalse(bridge.isPullToRefreshActive)
        assertEquals(0f, callbacks.pullOffsetPx, 0.01f)
        assertEquals(10f, callbacks.listScrollOffsetY, 0.01f)
    }

    @Test
    fun activeRangeSelection_suppressesPullToRefresh() {
        val callbacks = RecordingCallbacks(listScrollOffsetY = 0f)
        val bridge = Pan2dPullToRefreshBridge(callbacks)

        bridge.onDrag(
            drag = Offset(0f, 50f),
            totalDrag = Offset(0f, 50f),
            isSelectingRange = true,
        )

        assertFalse(bridge.isPullToRefreshActive)
        assertEquals(0, callbacks.postScrollCalls)
        assertEquals(0f, callbacks.pullOffsetPx, 0.01f)
    }

    @Test
    fun releaseWithDownwardVelocity_consumesDownwardVelocity() =
        runTest {
            val callbacks = RecordingCallbacks(listScrollOffsetY = 0f)
            val bridge = Pan2dPullToRefreshBridge(callbacks)

            bridge.onDrag(
                drag = Offset(0f, 80f),
                totalDrag = Offset(0f, 80f),
                isSelectingRange = false,
            )
            assertTrue(bridge.isPullToRefreshActive)

            val consumed = bridge.onRelease(Velocity(0f, 600f))
            assertEquals(600f, consumed.y, 0.01f)
            assertEquals(0f, abs(600f - consumed.y), 0.01f)
        }
}
