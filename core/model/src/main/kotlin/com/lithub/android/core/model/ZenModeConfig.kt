package com.lithub.android.core.model

import kotlinx.serialization.Serializable

/**
 * Configuration for LitHub Zen Mode.
 * Enabled by default with all four calm-focus pillars active.
 */
@Serializable
data class ZenModeConfig(
    val enabled: Boolean = true,
    val hideSocialMetrics: Boolean = true,
    val minimalistUi: Boolean = true,
    val immersiveReading: Boolean = true,
    val focusFiltering: Boolean = true,
) {
    val isHideSocialMetricsActive: Boolean
        get() = enabled && hideSocialMetrics

    val isMinimalistUiActive: Boolean
        get() = enabled && minimalistUi

    val isImmersiveReadingActive: Boolean
        get() = enabled && immersiveReading

    val isFocusFilteringActive: Boolean
        get() = enabled && focusFiltering

    val activePillarCount: Int
        get() =
            if (!enabled) {
                0
            } else {
                var count = 0
                if (hideSocialMetrics) count++
                if (minimalistUi) count++
                if (immersiveReading) count++
                if (focusFiltering) count++
                count
            }

    companion object {
        val Default = ZenModeConfig()
        val Reader =
            ZenModeConfig(
                enabled = true,
                hideSocialMetrics = false,
                minimalistUi = true,
                immersiveReading = true,
                focusFiltering = false,
            )
        val Off = ZenModeConfig(enabled = false)
    }
}
