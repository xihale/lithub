package com.lithub.android.profile.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.ui.platform.LocalDensity
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubTransitionOrigin
import com.lithub.android.core.designsystem.component.LocalLitHubTransitionOriginTracker
import com.lithub.android.core.designsystem.component.litHubContainerTransformLayer
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme

/**
 * Layered Settings navigation host keeping [SettingsHubScreen] mounted underneath
 * category sub-screens so predictive back reveals the hub instead of a blank canvas.
 */
@Composable
fun SettingsNavigationHost(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    modifier: Modifier = Modifier,
    initialCategory: SettingsCategory? = null,
) {
    var activeCategory by rememberSaveable { mutableStateOf(initialCategory) }
    var lastDisplayedCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    SideEffect {
        if (activeCategory != null) {
            lastDisplayedCategory = activeCategory
        }
    }
    val originTracker = LocalLitHubTransitionOriginTracker.current
    val density = LocalDensity.current
    val reducedMotion = LitHubTheme.reducedMotion
    val containerCornerPx = with(density) { LitHubMotion.ContainerTransformCornerRadius.toPx() }
    val containerShadowPx = with(density) { LitHubMotion.ContainerTransformShadowElevation.toPx() }

    val popToHub = remember { { activeCategory = null } }
    val onOpenCategory =
        remember(originTracker) {
            { selected: SettingsCategory ->
                originTracker?.captureFor(selected)
                activeCategory = selected
            }
        }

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
                enter = fadeIn(LitHubMotion.ContainerTransformEnterFloatSpec),
                exit = fadeOut(LitHubMotion.ContainerTransformExitFloatSpec),
                modifier = Modifier.fillMaxSize(),
            ) {
                val category = activeCategory ?: lastDisplayedCategory
                if (category != null) {
                    val origin =
                        remember(category, originTracker) {
                            originTracker?.getOrigin(category) ?: LitHubTransitionOrigin()
                        }
                    val progress by transition.animateFloat(
                        transitionSpec = {
                            if (targetState == androidx.compose.animation.EnterExitState.Visible) {
                                LitHubMotion.ContainerTransformEnterFloatSpec
                            } else {
                                LitHubMotion.ContainerTransformExitFloatSpec
                            }
                        },
                        label = "settings_container_progress",
                    ) { state ->
                        if (state == androidx.compose.animation.EnterExitState.Visible) 1f else 0f
                    }
                    Surface(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .litHubContainerTransformLayer(
                                    progress = { progress },
                                    origin = { origin },
                                    density = density,
                                    cornerRadiusPx = containerCornerPx,
                                    shadowElevationPx = containerShadowPx,
                                    reducedMotion = reducedMotion,
                                ),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        when (category) {
                            SettingsCategory.ZEN ->
                                ZenModeSettingsScreen(
                                    state = state,
                                    callbacks = callbacks,
                                    onBack = popToHub,
                                )
                            SettingsCategory.APPEARANCE_READING ->
                                AppearanceAndReadingSettingsScreen(
                                    state = state,
                                    callbacks = callbacks,
                                    onBack = popToHub,
                                )
                            SettingsCategory.WIDGETS ->
                                WidgetsHubScreen(
                                    onBack = popToHub,
                                    onSavePendingTrackedPreset = callbacks.onSavePendingTrackedPreset,
                                    onClearPendingTrackedPreset = callbacks.onClearPendingTrackedPreset,
                                )
                            SettingsCategory.ACCOUNTS ->
                                AccountsSettingsScreen(
                                    state = state,
                                    callbacks = callbacks,
                                    onBack = popToHub,
                                )
                            SettingsCategory.PRIVACY ->
                                PrivacySettingsScreen(
                                    state = state,
                                    callbacks = callbacks,
                                    onBack = popToHub,
                                )
                            SettingsCategory.SYNC_STORAGE ->
                                SyncAndStorageSettingsScreen(
                                    state = state,
                                    callbacks = callbacks,
                                    onBack = popToHub,
                                )
                            SettingsCategory.NETWORK ->
                                NetworkSettingsScreen(
                                    state = state,
                                    callbacks = callbacks,
                                    onBack = popToHub,
                                )
                            SettingsCategory.ABOUT ->
                                AboutSettingsScreen(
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
