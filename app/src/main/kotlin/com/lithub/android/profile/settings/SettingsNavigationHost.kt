package com.lithub.android.profile.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.theme.LitHubMotion

/**
 * Layered Settings navigation host managing transitions between the top-level
 * [SettingsHubScreen] and dedicated category sub-screens, with predictive back support.
 */
@Composable
fun SettingsNavigationHost(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    modifier: Modifier = Modifier,
) {
    var activeCategory by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }

    AnimatedContent(
        targetState = activeCategory,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            if (targetState != null && initialState == null) {
                (slideInHorizontally(LitHubMotion.DefaultOffsetSpatialSpec) { it / 5 } +
                    fadeIn(LitHubMotion.FastFloatEffectsSpec))
                    .togetherWith(
                        slideOutHorizontally(LitHubMotion.DefaultOffsetSpatialSpec) { -it / 10 } +
                            fadeOut(LitHubMotion.ExitFloatEffectsSpec),
                    )
            } else {
                (slideInHorizontally(LitHubMotion.DefaultOffsetSpatialSpec) { -it / 10 } +
                    fadeIn(LitHubMotion.FastFloatEffectsSpec))
                    .togetherWith(
                        slideOutHorizontally(LitHubMotion.DefaultOffsetSpatialSpec) { it / 5 } +
                            fadeOut(LitHubMotion.ExitFloatEffectsSpec),
                    )
            }
        },
        label = "settingsLayeredTransition",
    ) { category ->
        if (category == null) {
            SettingsHubScreen(
                state = state,
                onBack = callbacks.onBack,
                onOpenCategory = { selected -> activeCategory = selected },
                onOpenAccountSwitcher = callbacks.onOpenAccountSwitcher,
            )
        } else {
            val popToHub = { activeCategory = null }
            LitHubPredictiveBackContainer(
                enabled = true,
                onBack = popToHub,
            ) {
                when (category) {
                    SettingsCategory.ZEN -> ZenModeSettingsScreen(
                        state = state,
                        callbacks = callbacks,
                        onBack = popToHub,
                    )
                    SettingsCategory.APPEARANCE -> AppearanceSettingsScreen(
                        state = state,
                        callbacks = callbacks,
                        onBack = popToHub,
                    )
                    SettingsCategory.READING -> ReadingSettingsScreen(
                        state = state,
                        callbacks = callbacks,
                        onBack = popToHub,
                    )
                    SettingsCategory.SYNC -> SyncSettingsScreen(
                        state = state,
                        callbacks = callbacks,
                        onBack = popToHub,
                    )
                    SettingsCategory.NETWORK -> NetworkSettingsScreen(
                        state = state,
                        callbacks = callbacks,
                        onBack = popToHub,
                    )
                    SettingsCategory.PRIVACY -> PrivacySettingsScreen(
                        state = state,
                        callbacks = callbacks,
                        onBack = popToHub,
                    )
                    SettingsCategory.STORAGE -> StorageSettingsScreen(
                        state = state,
                        callbacks = callbacks,
                        onBack = popToHub,
                    )
                    SettingsCategory.ACCOUNTS -> AccountsSettingsScreen(
                        state = state,
                        callbacks = callbacks,
                        onBack = popToHub,
                    )
                    SettingsCategory.ABOUT -> AboutSettingsScreen(
                        state = state,
                        callbacks = callbacks,
                        onBack = popToHub,
                    )
                }
            }
        }
    }
}
