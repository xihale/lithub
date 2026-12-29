package com.lithub.android.profile

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.onboarding.OnboardingPermissionStatus
import com.lithub.android.profile.settings.NotificationsSettingsScreen
import com.lithub.android.profile.settings.PrivacySettingsScreen
import com.lithub.android.profile.settings.SettingsCallbacks
import com.lithub.android.profile.settings.SettingsHubScreen
import com.lithub.android.profile.settings.SettingsRouteUiState
import com.lithub.android.profile.settings.SyncAndStorageSettingsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsPermissionQueryLifecycleTest {
    @get:Rule
    val composeRule = createComposeRule()

    private class FakeLifecycleOwner(
        initialState: Lifecycle.State = Lifecycle.State.RESUMED,
    ) : LifecycleOwner {
        val registry: LifecycleRegistry =
            LifecycleRegistry.createUnsafe(this).apply {
                currentState = initialState
            }

        override val lifecycle: Lifecycle
            get() = registry
    }

    private class CountingSystemServiceContext(
        base: Context,
    ) : ContextWrapper(base) {
        var notificationServiceLookups = 0
        var powerServiceLookups = 0
        var biometricServiceLookups = 0
        var keyguardServiceLookups = 0
        var packageManagerLookups = 0

        override fun getApplicationContext(): Context = this

        override fun getSystemService(name: String): Any? {
            when (name) {
                NOTIFICATION_SERVICE -> notificationServiceLookups++
                POWER_SERVICE -> powerServiceLookups++
                BIOMETRIC_SERVICE -> biometricServiceLookups++
                KEYGUARD_SERVICE -> keyguardServiceLookups++
            }
            return super.getSystemService(name)
        }

        override fun getPackageManager(): PackageManager {
            packageManagerLookups++
            return super.getPackageManager()
        }
    }

    @Test
    fun notificationsSettingsScreen_queriesOnceOnEntryAndOncePerSubsequentResume() {
        val state = SettingsRouteUiState().displayState.copy(backgroundSyncEnabled = true)
        val lifecycleOwner = FakeLifecycleOwner(Lifecycle.State.RESUMED)
        var granted = false
        var queryCount = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                LitHubTheme {
                    NotificationsSettingsScreen(
                        state = state,
                        callbacks = noOpSettingsCallbacks(),
                        onBack = {},
                        queryPermissionStatus = {
                            queryCount++
                            OnboardingPermissionStatus(notificationsGranted = granted)
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(1, queryCount)
        composeRule.onNodeWithText("Allow notifications").assertIsDisplayed()

        granted = true
        composeRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.waitForIdle()
        assertEquals(2, queryCount)
        composeRule.onNodeWithText("Allow notifications").assertDoesNotExist()

        composeRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.waitForIdle()
        assertEquals(3, queryCount)
    }

    @Test
    fun notificationsSettingsScreen_defaultQueryChecksNotificationsWithoutPowerOrBiometric() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val state = SettingsRouteUiState().displayState.copy(backgroundSyncEnabled = true)
        val lifecycleOwner = FakeLifecycleOwner(Lifecycle.State.RESUMED)
        lateinit var countingContext: CountingSystemServiceContext

        composeRule.setContent {
            val base = LocalContext.current
            countingContext = CountingSystemServiceContext(base)
            CompositionLocalProvider(
                LocalContext provides countingContext,
                LocalLifecycleOwner provides lifecycleOwner,
            ) {
                LitHubTheme {
                    NotificationsSettingsScreen(
                        state = state,
                        callbacks = noOpSettingsCallbacks(),
                        onBack = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(1, countingContext.notificationServiceLookups)
        assertEquals(0, countingContext.powerServiceLookups)
        assertEquals(0, countingContext.biometricServiceLookups)
        assertEquals(0, countingContext.keyguardServiceLookups)

        composeRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.waitForIdle()

        assertEquals(2, countingContext.notificationServiceLookups)
        assertEquals(0, countingContext.powerServiceLookups)
        assertEquals(0, countingContext.biometricServiceLookups)
        assertEquals(0, countingContext.keyguardServiceLookups)
    }

    @Test
    fun syncAndStorageSettingsScreen_queriesBatteryOnlyOnceOnEntryAndOncePerResume() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val state = SettingsRouteUiState().displayState.copy(backgroundSyncEnabled = true)
        val lifecycleOwner = FakeLifecycleOwner(Lifecycle.State.RESUMED)
        lateinit var countingContext: CountingSystemServiceContext

        composeRule.setContent {
            val base = LocalContext.current
            countingContext = CountingSystemServiceContext(base)
            LitHubTheme {
                CompositionLocalProvider(
                    LocalContext provides countingContext,
                    LocalLifecycleOwner provides lifecycleOwner,
                ) {
                    SyncAndStorageSettingsScreen(
                        state = state,
                        callbacks = noOpSettingsCallbacks(),
                        onBack = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(1, countingContext.powerServiceLookups)
        assertEquals(0, countingContext.notificationServiceLookups)
        assertEquals(0, countingContext.biometricServiceLookups)
        assertEquals(0, countingContext.keyguardServiceLookups)
        val initialPackageManagerLookups = countingContext.packageManagerLookups

        composeRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.waitForIdle()

        assertEquals(2, countingContext.powerServiceLookups)
        assertEquals(0, countingContext.notificationServiceLookups)
        assertEquals(0, countingContext.biometricServiceLookups)
        assertEquals(0, countingContext.keyguardServiceLookups)
        assertEquals(initialPackageManagerLookups, countingContext.packageManagerLookups)
    }

    @Test
    fun syncAndStorageSettingsScreen_updatesBatteryBadgeOnSubsequentResume() {
        val state = SettingsRouteUiState().displayState.copy(backgroundSyncEnabled = true)
        val lifecycleOwner = FakeLifecycleOwner(Lifecycle.State.RESUMED)
        var unrestricted = false
        var queryCount = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                LitHubTheme {
                    SyncAndStorageSettingsScreen(
                        state = state,
                        callbacks = noOpSettingsCallbacks(),
                        onBack = {},
                        isIgnoringBatteryOptimizations = {
                            queryCount++
                            unrestricted
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(1, queryCount)
        composeRule.onNodeWithText("Optimized").performScrollTo().assertIsDisplayed()

        unrestricted = true
        composeRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.waitForIdle()
        assertEquals(2, queryCount)
        composeRule.onNodeWithText("Unrestricted").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun privacySettingsScreen_queriesBiometricOnceOnEntryAndOncePerResume() {
        val state = SettingsRouteUiState().displayState
        val lifecycleOwner = FakeLifecycleOwner(Lifecycle.State.RESUMED)
        var supportsBiometric = false
        var queryCount = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                LitHubTheme {
                    PrivacySettingsScreen(
                        state = state,
                        callbacks = noOpSettingsCallbacks(),
                        onBack = {},
                        canUseBiometricLock = {
                            queryCount++
                            supportsBiometric
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(1, queryCount)

        supportsBiometric = true
        composeRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.waitForIdle()
        assertEquals(2, queryCount)
    }

    @Test
    fun settingsHubScreen_queriesNotificationsOnceOnEntryAndOncePerResume() {
        val state = SettingsRouteUiState().displayState.copy(backgroundSyncEnabled = true)
        val lifecycleOwner = FakeLifecycleOwner(Lifecycle.State.RESUMED)
        var notificationsEnabled = false
        var queryCount = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                LitHubTheme {
                    SettingsHubScreen(
                        state = state,
                        onBack = {},
                        onOpenCategory = {},
                        onOpenAccountSwitcher = {},
                        areNotificationsEnabled = {
                            queryCount++
                            notificationsEnabled
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(1, queryCount)

        notificationsEnabled = true
        composeRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.waitForIdle()
        assertEquals(2, queryCount)
    }

    private fun noOpSettingsCallbacks(): SettingsCallbacks =
        SettingsCallbacks(
            onBack = {},
            onSelectTheme = {},
            onTogglePureBlackDarkMode = {},
            onToggleHideStatusBar = {},
            onToggleDynamicColor = {},
            onSelectThemeContrast = {},
            onToggleReducedMotion = {},
            onToggleHapticFeedback = {},
            onSelectDefaultStartTab = {},
            onSelectAppLanguage = {},
            onSelectSvgDarkModeAdaptation = {},
            onSelectCodeTheme = {},
            onChangeCodeFontSizeSp = {},
            onToggleCodeWordWrapDefault = {},
            onToggleOpenLinksInCustomTabs = {},
            onToggleBackgroundSync = {},
            onSelectBackgroundSyncInterval = {},
            onToggleWorkingHoursEnabled = {},
            onToggleWorkingHoursDay = {},
            onToggleAlertReason = { _, _ -> },
            onReplayPendingActions = {},
            onSyncNow = {},
            onToggleDoh = {},
            onToggleSniDisguise = {},
            onRefreshDnsNodes = {},
            onToggleDnsOnlyMode = {},
            onToggleDnsAutoRefresh = {},
            onSelectDnsAutoRefreshInterval = {},
            onCopyDnsNodeIps = { _, _ -> },
            onToggleBiometricLock = {},
            onSelectBiometricTimeout = {},
            onTogglePrivacyScreen = {},
            onRefreshCacheStats = {},
            onClearCache = {},
            onOpenSavedReplies = {},
            onOpenAccountSwitcher = {},
            onSignOut = {},
            onOpenUrl = {},
            onToggleZenMode = {},
            onToggleZenHideSocialMetrics = {},
            onToggleZenMinimalistUi = {},
            onToggleZenImmersiveReading = {},
            onToggleZenFocusFiltering = {},
            onApplyZenPreset = {},
        )
}
