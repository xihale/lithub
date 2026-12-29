package com.lithub.android.profile.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.profile.AccountSwitcherSheet

/**
 * Top-level detail route wrapper for Settings, decoupling [SettingsNavigationHost]
 * and its account switcher from [com.lithub.android.profile.ProfileScreen].
 */
@Composable
fun SettingsRouteScreen(
    onBack: () -> Unit,
    onOpenSavedReplies: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onAddAccount: () -> Unit,
    modifier: Modifier = Modifier,
    initialCategory: SettingsCategory? = null,
    categoryNavigationToken: Int = 0,
    onActiveCategoryChanged: (SettingsCategory?) -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showAccountSwitcher by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshCacheStats()
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message.resolve(context))
        viewModel.clearStatusMessage()
    }

    Box(modifier = modifier.fillMaxSize()) {
        SettingsNavigationHost(
            state = uiState.displayState,
            initialCategory = initialCategory,
            categoryNavigationToken = categoryNavigationToken,
            onActiveCategoryChanged = onActiveCategoryChanged,
            callbacks =
                rememberSettingsCallbacks(
                    viewModel = viewModel,
                    onBack = onBack,
                    onOpenSavedReplies = onOpenSavedReplies,
                    onOpenUrl = onOpenUrl,
                    onOpenAccountSwitcher = { showAccountSwitcher = true },
                ),
        )

        if (showAccountSwitcher) {
            SettingsAccountSwitcherOverlay(
                uiState = uiState,
                viewModel = viewModel,
                onBack = onBack,
                onAddAccount = {
                    showAccountSwitcher = false
                    onAddAccount()
                },
                onDismiss = { showAccountSwitcher = false },
            )
        }

        LitHubSnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .imePadding(),
        )
    }
}

private fun rememberSettingsCallbacks(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenSavedReplies: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenAccountSwitcher: () -> Unit,
): SettingsCallbacks =
    SettingsCallbacks(
        onBack = onBack,
        onSelectTheme = viewModel::setThemeMode,
        onTogglePureBlackDarkMode = viewModel::setPureBlackDarkMode,
        onToggleHideStatusBar = viewModel::setHideStatusBar,
        onToggleDynamicColor = viewModel::setDynamicColor,
        onSelectThemeContrast = viewModel::setThemeContrast,
        onToggleReducedMotion = viewModel::setReducedMotionEnabled,
        onToggleHapticFeedback = viewModel::setHapticFeedbackEnabled,
        onSelectDefaultStartTab = viewModel::setDefaultStartTab,
        onSelectAppLanguage = viewModel::setAppLanguageTag,
        onSelectSvgDarkModeAdaptation = viewModel::setSvgDarkModeAdaptation,
        onSelectCodeTheme = viewModel::selectCodeTheme,
        onChangeCodeFontSizeSp = viewModel::setCodeFontSizeSp,
        onToggleCodeWordWrapDefault = viewModel::setCodeWordWrapDefault,
        onToggleOpenLinksInCustomTabs = viewModel::setOpenLinksInCustomTabs,
        onToggleBackgroundSync = viewModel::setBackgroundSyncEnabled,
        onSelectBackgroundSyncInterval = viewModel::setBackgroundSyncIntervalMinutes,
        onToggleWorkingHoursEnabled = viewModel::setWorkingHoursEnabled,
        onToggleWorkingHoursDay = viewModel::toggleWorkingHoursDay,
        onSelectWorkingHoursStartMinute = viewModel::setWorkingHoursStartMinute,
        onSelectWorkingHoursEndMinute = viewModel::setWorkingHoursEndMinute,
        onToggleDeferredDigest = viewModel::setDeferredDigestEnabled,
        onToggleSecurityAlertsBypassWorkingHours = viewModel::setSecurityAlertsBypassWorkingHours,
        onToggleAlertReason = viewModel::setAlertReasonEnabled,
        onReplayPendingActions = viewModel::replayPendingActions,
        onRetryFailedAction = viewModel::retryFailedAction,
        onRetryAllFailedActions = viewModel::retryAllFailedActions,
        onDiscardOfflineAction = viewModel::discardOfflineAction,
        onDiscardAllFailedActions = viewModel::discardAllFailedActions,
        onSyncNow = viewModel::syncNow,
        onToggleDoh = viewModel::setDohEnabled,
        onToggleSniDisguise = viewModel::setSniDisguiseEnabled,
        onRefreshDnsNodes = viewModel::refreshDnsNodes,
        onToggleDnsOnlyMode = viewModel::setDnsOnlyMode,
        onToggleDnsAutoRefresh = viewModel::setDnsAutoRefreshEnabled,
        onSelectDnsAutoRefreshInterval = viewModel::setDnsAutoRefreshIntervalMinutes,
        onCopyDnsNodeIps = viewModel::copyDnsNodeIps,
        onToggleBiometricLock = viewModel::setBiometricLockEnabled,
        onSelectBiometricTimeout = viewModel::setBiometricLockTimeoutSeconds,
        onTogglePrivacyScreen = viewModel::setPrivacyScreenEnabled,
        onRefreshCacheStats = viewModel::refreshCacheStats,
        onClearCache = viewModel::clearLocalCache,
        onOpenSavedReplies = onOpenSavedReplies,
        onOpenAccountSwitcher = onOpenAccountSwitcher,
        onSignOut = { viewModel.signOut(onSignedOut = onBack) },
        onOpenUrl = onOpenUrl,
        onToggleZenMode = viewModel::setZenModeEnabled,
        onToggleZenHideSocialMetrics = viewModel::setZenHideSocialMetrics,
        onToggleZenMinimalistUi = viewModel::setZenMinimalistUi,
        onToggleZenImmersiveReading = viewModel::setZenImmersiveReading,
        onToggleZenFocusFiltering = viewModel::setZenFocusFiltering,
        onApplyZenPreset = viewModel::applyZenPreset,
        onSavePendingTrackedPreset = viewModel::savePendingTrackedWidgetPreset,
        onClearPendingTrackedPreset = viewModel::clearPendingTrackedWidgetPreset,
    )

@Composable
private fun SettingsAccountSwitcherOverlay(
    uiState: SettingsRouteUiState,
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onAddAccount: () -> Unit,
    onDismiss: () -> Unit,
) {
    val signedInUser = uiState.signedInUser
    val effectiveAccounts =
        uiState.accounts.ifEmpty {
            listOfNotNull(
                signedInUser?.let { user ->
                    StoredAccount(
                        login = user.login,
                        displayName = user.name.takeIf { it.isNotBlank() },
                        avatarUrl = user.avatarUrl.takeIf { it.isNotBlank() },
                        accessToken = "",
                        authMethod = "token",
                    )
                },
            )
        }
    AccountSwitcherSheet(
        accounts = effectiveAccounts,
        activeAccountLogin = uiState.activeAccountLogin ?: signedInUser?.login,
        activeAccountKey = uiState.activeAccountKey,
        onSelectAccount = { login, host ->
            viewModel.switchAccount(login = login, host = host, onSwitched = onBack)
        },
        onRemoveAccount = { login, host ->
            viewModel.removeAccount(login = login, host = host)
        },
        onAddAccount = onAddAccount,
        onDismiss = onDismiss,
    )
}
