package com.lithub.android.profile

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.WorkingHoursConfig
import com.lithub.android.onboarding.OnboardingPermissionStatus
import com.lithub.android.profile.settings.NotificationsSettingsScreen
import com.lithub.android.profile.settings.SettingsCallbacks
import com.lithub.android.profile.settings.SettingsCategory
import com.lithub.android.profile.settings.SettingsHubScreen
import com.lithub.android.profile.settings.SettingsRouteUiState
import com.lithub.android.profile.settings.SyncAndStorageSettingsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsAndDialogBehaviorTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun destructiveConfirmDialog_confirmsAndDismissesWhenNotLoading() {
        var confirmCalls = 0
        var dismissCalls = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubDestructiveConfirmDialog(
                    title = "Delete item?",
                    message = "This cannot be undone.",
                    confirmLabel = "Delete",
                    onConfirm = { confirmCalls++ },
                    onDismiss = { dismissCalls++ },
                )
            }
        }

        composeRule.onNodeWithText("Delete item?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Cancel").performClick()

        assertEquals(1, confirmCalls)
        assertEquals(1, dismissCalls)
    }

    @Test
    fun destructiveConfirmDialog_disablesActionsWhileLoading() {
        var confirmCalls = 0
        var dismissCalls = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubDestructiveConfirmDialog(
                    title = "Delete gist?",
                    message = "Removing gist from GitHub.",
                    confirmLabel = "Delete",
                    isLoading = true,
                    onConfirm = { confirmCalls++ },
                    onDismiss = { dismissCalls++ },
                )
            }
        }

        composeRule.onNodeWithText("Delete gist?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").assertIsNotEnabled()
        composeRule.onNodeWithText("Delete").assertDoesNotExist()
        assertEquals(0, confirmCalls)
        assertEquals(0, dismissCalls)
    }

    @Test
    fun syncAndStorageScreen_focusesOnSyncQueueAndStorageWithoutNotificationControls() {
        val state = SettingsRouteUiState().displayState.copy(backgroundSyncEnabled = true)
        val callbacks = noOpSettingsCallbacks()

        composeRule.setContent {
            LitHubTheme {
                SyncAndStorageSettingsScreen(
                    state = state,
                    callbacks = callbacks,
                    onBack = {},
                )
            }
        }

        // Only Background sync should render a toggleable Switch; battery permission row is an action button.
        composeRule
            .onAllNodes(isToggleable())
            .assertCountEquals(1)

        composeRule
            .onNodeWithText("Unrestricted battery")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))

        composeRule.onNodeWithText("Alerts for mentions, PR reviews, and downloads").assertDoesNotExist()
        composeRule.onNodeWithText("Working hours").assertDoesNotExist()
        composeRule.onNodeWithText("Alert Reasons").assertDoesNotExist()
    }

    @Test
    fun settingsHub_displaysNotificationsRowAndOpensCategory() {
        val state = SettingsRouteUiState().displayState.copy(backgroundSyncEnabled = true)
        var openedCategory: SettingsCategory? = null

        composeRule.setContent {
            LitHubTheme {
                SettingsHubScreen(
                    state = state,
                    onBack = {},
                    onOpenCategory = { openedCategory = it },
                    onOpenAccountSwitcher = {},
                )
            }
        }

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Notifications"))
        composeRule
            .onNodeWithText("Notifications")
            .assertIsDisplayed()
            .performClick()

        assertEquals(SettingsCategory.NOTIFICATIONS, openedCategory)
    }

    @Test
    fun notificationsScreen_gatesWorkingHoursAndAlertReasonsWhenBackgroundSyncOff() {
        var enabledSync = false
        var toggledWorkingHours = false
        var toggledDay: DayOfWeek? = null
        var toggledReason: NotificationReason? = null
        val state =
            SettingsRouteUiState().displayState.copy(
                backgroundSyncEnabled = false,
                workingHours = WorkingHoursConfig.Default.copy(enabled = true),
            )
        val callbacks =
            noOpSettingsCallbacks(
                onToggleBackgroundSync = { enabledSync = it },
                onToggleWorkingHoursEnabled = { toggledWorkingHours = true },
                onToggleWorkingHoursDay = { toggledDay = it },
                onToggleAlertReason = { reason, _ -> toggledReason = reason },
            )

        composeRule.setContent {
            LitHubTheme {
                NotificationsSettingsScreen(
                    state = state,
                    callbacks = callbacks,
                    onBack = {},
                    queryPermissionStatus = { OnboardingPermissionStatus(notificationsGranted = true) },
                )
            }
        }

        // System permission row is an action button, not a switch.
        composeRule
            .onNodeWithText("Alerts for mentions, PR reviews, and downloads")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))

        // Inline gating banner offers one-tap recovery to enable background sync.
        composeRule.onNodeWithText("Enable background sync").assertIsDisplayed().performClick()
        assertTrue(enabledSync)

        // Working Hours controls are disabled.
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Working hours"))
        composeRule.onNodeWithText("Working hours").assertIsNotEnabled()
        composeRule.onNodeWithText("Mon").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("Start time").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("End time").performScrollTo().assertIsNotEnabled()

        // Alert Reasons disclosure starts collapsed with active count, and reveals disabled switches when expanded.
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Alert Reasons"))
        composeRule.onNodeWithText("6 of 12 active").assertIsDisplayed()
        composeRule.onNodeWithText("Review requested").assertDoesNotExist()
        composeRule.onNodeWithText("Alert Reasons").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Review requested"))
        composeRule.onNodeWithText("Review requested").assertIsNotEnabled()

        assertEquals(false, toggledWorkingHours)
        assertEquals(null, toggledDay)
        assertEquals(null, toggledReason)
    }

    @Test
    fun notificationsScreen_gatesControlsWhenOsPermissionDenied() {
        val state =
            SettingsRouteUiState().displayState.copy(
                backgroundSyncEnabled = true,
                workingHours = WorkingHoursConfig.Default.copy(enabled = true),
            )

        composeRule.setContent {
            LitHubTheme {
                NotificationsSettingsScreen(
                    state = state,
                    callbacks = noOpSettingsCallbacks(),
                    onBack = {},
                    queryPermissionStatus = { OnboardingPermissionStatus(notificationsGranted = false) },
                )
            }
        }

        composeRule.onNodeWithText("Allow notifications").assertIsDisplayed()
        composeRule.onNodeWithText("Working hours").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("Start time").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun notificationsScreen_enablesWorkingHoursAndAlertReasonsWhenPrerequisitesMet() {
        var toggledDay: DayOfWeek? = null
        var toggledReason: Pair<NotificationReason, Boolean>? = null
        val state =
            SettingsRouteUiState().displayState.copy(
                backgroundSyncEnabled = true,
                workingHours = WorkingHoursConfig.Default.copy(enabled = true),
            )
        val callbacks =
            noOpSettingsCallbacks(
                onToggleWorkingHoursDay = { toggledDay = it },
                onToggleAlertReason = { reason, enabled -> toggledReason = reason to enabled },
            )

        composeRule.setContent {
            LitHubTheme {
                NotificationsSettingsScreen(
                    state = state,
                    callbacks = callbacks,
                    onBack = {},
                    queryPermissionStatus = { OnboardingPermissionStatus(notificationsGranted = true) },
                )
            }
        }

        composeRule.onNodeWithText("Allow notifications").assertDoesNotExist()
        composeRule.onNodeWithText("Enable background sync").assertDoesNotExist()

        composeRule.onNodeWithText("Working hours").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithText("Start time").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithText("End time").performScrollTo().assertIsEnabled()
        composeRule
            .onNodeWithText("Mon")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        assertEquals(DayOfWeek.MONDAY, toggledDay)

        // Expand Alert Reasons disclosure and toggle a reason.
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Alert Reasons"))
        composeRule.onNodeWithText("Alert Reasons").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Review requested"))
        composeRule.onNodeWithText("Review requested").assertIsEnabled().performClick()
        assertEquals(NotificationReason.REVIEW_REQUESTED to false, toggledReason)
    }

    private fun noOpSettingsCallbacks(
        onClearCache: () -> Unit = {},
        onToggleBackgroundSync: (Boolean) -> Unit = {},
        onToggleWorkingHoursEnabled: (Boolean) -> Unit = {},
        onToggleWorkingHoursDay: (DayOfWeek) -> Unit = {},
        onToggleAlertReason: (NotificationReason, Boolean) -> Unit = { _, _ -> },
    ): SettingsCallbacks =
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
            onToggleBackgroundSync = onToggleBackgroundSync,
            onSelectBackgroundSyncInterval = {},
            onToggleWorkingHoursEnabled = onToggleWorkingHoursEnabled,
            onToggleWorkingHoursDay = onToggleWorkingHoursDay,
            onToggleAlertReason = onToggleAlertReason,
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
            onClearCache = onClearCache,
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
