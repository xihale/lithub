package com.lithub.android.core.designsystem.component

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import com.lithub.android.core.designsystem.theme.LocalHapticFeedbackEnabled

/**
 * Semantic haptic feedback wrapper leveraging modern Android 11–14+
 * [HapticFeedbackConstants] (`CONFIRM`, `REJECT`, `TOGGLE_ON`, `TOGGLE_OFF`,
 * `SEGMENT_TICK`, `GESTURE_THRESHOLD_ACTIVATE`) with graceful fallbacks on older APIs.
 *
 * Respects [LocalHapticFeedbackEnabled] and becomes a no-op when haptic feedback is disabled.
 */
@Immutable
class LitHubHaptics internal constructor(
    private val enabled: Boolean,
    private val performHaptic: (Int) -> Unit,
) {
    constructor(
        view: View,
        enabled: Boolean = true,
    ) : this(
        enabled = enabled,
        performHaptic = { constant -> view.performHapticFeedback(constant) },
    )

    private fun perform(constant: Int) {
        if (!enabled) return
        performHaptic(constant)
    }

    fun confirm() {
        val constant =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
        perform(constant)
    }

    fun reject() {
        val constant =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
        perform(constant)
    }

    fun toggleOn() {
        val constant =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.TOGGLE_ON
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        perform(constant)
    }

    fun toggleOff() {
        val constant =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.TOGGLE_OFF
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        perform(constant)
    }

    fun segmentTick() {
        val constant =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.SEGMENT_TICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        perform(constant)
    }

    fun gestureActivate() {
        val constant =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
        perform(constant)
    }
}

@Composable
fun rememberLitHubHaptics(): LitHubHaptics {
    val view = LocalView.current
    val enabled = LocalHapticFeedbackEnabled.current
    return remember(view, enabled) { LitHubHaptics(view, enabled) }
}
