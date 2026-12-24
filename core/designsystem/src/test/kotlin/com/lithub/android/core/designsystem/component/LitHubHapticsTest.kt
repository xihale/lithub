package com.lithub.android.core.designsystem.component

import android.os.Build
import android.view.HapticFeedbackConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubHapticsTest {
    @Test
    fun `disabled haptics performs zero feedback calls across all semantic methods`() {
        val recorded = mutableListOf<Int>()
        val haptics =
            LitHubHaptics(
                enabled = false,
                performHaptic = { constant -> recorded.add(constant) },
            )

        haptics.confirm()
        haptics.reject()
        haptics.toggleOn()
        haptics.toggleOff()
        haptics.segmentTick()
        haptics.gestureActivate()

        assertTrue("Expected zero haptic calls when disabled, got $recorded", recorded.isEmpty())
    }

    @Test
    fun `enabled haptics dispatches expected feedback constant for each semantic method`() {
        val recorded = mutableListOf<Int>()
        val haptics =
            LitHubHaptics(
                enabled = true,
                performHaptic = { constant -> recorded.add(constant) },
            )

        haptics.confirm()
        haptics.reject()
        haptics.toggleOn()
        haptics.toggleOff()
        haptics.segmentTick()
        haptics.gestureActivate()

        val expectedConfirm =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
        val expectedReject =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
        val expectedToggleOn =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.TOGGLE_ON
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        val expectedToggleOff =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.TOGGLE_OFF
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        val expectedSegmentTick =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.SEGMENT_TICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        val expectedGestureActivate =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }

        assertEquals(
            listOf(
                expectedConfirm,
                expectedReject,
                expectedToggleOn,
                expectedToggleOff,
                expectedSegmentTick,
                expectedGestureActivate,
            ),
            recorded,
        )
    }
}
