package com.lithub.android.profile.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.theme.LitHubMotion

/**
 * Layered Settings navigation host keeping [SettingsHubScreen] mounted underneath
 * category sub-screens so predictive back reveals the hub instead of a blank canvas.
 */
@Composable
fun SettingsNavigationHost(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    modifier: Modifier = Modifier,
) {
    var activeCategory by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }
    var lastDisplayedCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    SideEffect {
        if (activeCategory != null) {
            lastDisplayedCategory = activeCategory
        }
    }
    val popToHub = remember { { activeCategory = null } }
    val onOpenCategory = remember { { selected: SettingsCategory -> activeCategory = selected } }

    Box(modifier = modifier.fillMaxSize()) {
        SettingsHubScreen(
            state = state,
            onBack = callbacks.onBack,
            onOpenCategory = onOpenCategory,
            onOpenAccountSwitcher = callbacks.onOpenAccountSwitcher,
        )

        LitHubPredictiveBackContainer(
            enabled = activeCategory != null,
            dismissHandlesExit = true,
            onBack = popToHub,
            modifier = Modifier.fillMaxSize(),
        ) {
            AnimatedVisibility(
                visible = activeCategory != null,
                enter = slideInHorizontally(LitHubMotion.DefaultOffsetSpatialSpec) { it / 5 } +
                    fadeIn(LitHubMotion.FastFloatEffectsSpec),
                exit = slideOutHorizontally(LitHubMotion.DefaultOffsetSpatialSpec) { it / 5 } +
                    fadeOut(LitHubMotion.ExitFloatEffectsSpec),
                modifier = Modifier.fillMaxSize(),
            ) {
                val category = activeCategory ?: lastDisplayedCategory
                if (category != null) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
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
                            SettingsCategory.WIDGETS -> WidgetsHubScreen(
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
    }
}
