package com.lithub.android.profile

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.profile.settings.SettingsCallbacks
import com.lithub.android.profile.settings.SettingsRouteUiState
import com.lithub.android.profile.settings.SyncAndStorageSettingsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
    fun syncAndStorageScreen_rendersSystemPermissionsAsActionRowsNotSwitches() {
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

        // Only Background sync should render a toggleable Switch; system permission rows are action buttons.
        composeRule
            .onAllNodes(isToggleable())
            .assertCountEquals(1)

        composeRule
            .onNodeWithText("Alerts for mentions, PR reviews, and downloads")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        composeRule
            .onNodeWithText("Unrestricted battery")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    private fun noOpSettingsCallbacks(onClearCache: () -> Unit = {}): SettingsCallbacks =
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
