package com.lithub.android.feature.pr

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs

internal interface Pan2dPullToRefreshCallbacks {
    fun scrollHorizontal(delta: Float): Float

    fun scrollVertical(delta: Float): Float

    fun dispatchPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset

    fun dispatchPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset

    suspend fun dispatchPreFling(available: Velocity): Velocity
}

internal class Pan2dPullToRefreshBridge(
    private val callbacks: Pan2dPullToRefreshCallbacks,
) {
    var isPullToRefreshActive: Boolean = false
        private set

    fun onDrag(
        drag: Offset,
        totalDrag: Offset,
        isSelectingRange: Boolean,
    ) {
        var remainingY = drag.y
        if (isPullToRefreshActive && remainingY < 0f) {
            val preConsumed =
                callbacks.dispatchPreScroll(
                    available = Offset(0f, remainingY),
                    source = NestedScrollSource.UserInput,
                )
            remainingY -= preConsumed.y
            if (abs(preConsumed.y) < abs(drag.y)) {
                isPullToRefreshActive = false
            }
        }

        if (!isPullToRefreshActive && drag.x != 0f) {
            callbacks.scrollHorizontal(-drag.x)
        }

        if (remainingY == 0f) return

        val rawConsumedY = callbacks.scrollVertical(-remainingY)
        val consumedByListY = -rawConsumedY
        val unconsumedY = remainingY - consumedByListY

        val verticalDominates = abs(drag.y) > abs(drag.x) && abs(totalDrag.y) > abs(totalDrag.x)
        val canDispatchPull =
            !isSelectingRange &&
                unconsumedY > 0f &&
                (isPullToRefreshActive || verticalDominates)
        if (canDispatchPull) {
            val postConsumed =
                callbacks.dispatchPostScroll(
                    consumed = Offset(0f, consumedByListY),
                    available = Offset(0f, unconsumedY),
                    source = NestedScrollSource.UserInput,
                )
            if (postConsumed.y > 0f) {
                isPullToRefreshActive = true
            }
        }
    }

    suspend fun onRelease(velocity: Velocity): Velocity {
        if (!isPullToRefreshActive) return Velocity.Zero
        isPullToRefreshActive = false
        return callbacks.dispatchPreFling(Velocity(0f, velocity.y))
    }
}
