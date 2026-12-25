package com.lithub.android.profile.settings

import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.WorkingHoursConfig
import com.lithub.android.core.model.ZenModeConfig
import java.time.DayOfWeek

/**
 * Snapshot of all settings values displayed across the Settings Hub and sub-screens.
 */
data class SettingsDisplayState(
    val zenMode: ZenModeConfig = ZenModeConfig.Default,
    val themeMode: ThemeMode,
    val pureBlackDarkMode: Boolean,
    val hideStatusBar: Boolean = false,
    val dynamicColor: Boolean,
    val themeContrast: String,
    val reducedMotionEnabled: Boolean,
    val hapticFeedbackEnabled: Boolean,
    val defaultStartTab: String,
    val appLanguageTag: String,
    val svgDarkModeAdaptation: String,
    val codeTheme: CodeTheme,
    val codeFontSizeSp: Int,
    val codeWordWrapDefault: Boolean,
    val openLinksInCustomTabs: Boolean,
    val backgroundSyncEnabled: Boolean,
    val backgroundSyncIntervalMinutes: Int,
    val workingHours: WorkingHoursConfig = WorkingHoursConfig.Default,
    val alertReasons: Set<NotificationReason> = WorkingHoursConfig.DEFAULT_ALERT_REASONS,
    val isSyncing: Boolean,
    val isReplayingPending: Boolean,
    val pendingActionsCount: Int,
    val failedActionsCount: Int = 0,
    val offlineQueueActions: List<OfflinePendingAction> = emptyList(),
    val cachedRepoCount: Int,
    val cachedPrCount: Int,
    val unreadNotificationCount: Int,
    val dohEnabled: Boolean,
    val sniDisguiseEnabled: Boolean,
    val dnsOnlyMode: Boolean = false,
    val dnsAutoRefreshEnabled: Boolean = true,
    val dnsAutoRefreshIntervalMinutes: Int = DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES,
    val dnsSnapshot: DnsOptimizationSnapshot = DnsOptimizationSnapshot(),
    val activeHost: String,
    val activeApiBaseUrl: String,
    val biometricLockEnabled: Boolean,
    val biometricLockTimeoutSeconds: Int,
    val privacyScreenEnabled: Boolean,
    val cacheStorageStats: CacheStorageStats,
    val activeAccountLogin: String?,
    val activeAccountDisplayName: String?,
    val activeAccountAvatarUrl: String?,
    val accountCount: Int,
    val savedRepliesCount: Int,
)

/**
 * Action callbacks invoked by the Settings Hub and sub-screens.
 */
data class SettingsCallbacks(
    val onBack: () -> Unit,
    val onSelectTheme: (ThemeMode) -> Unit,
    val onTogglePureBlackDarkMode: (Boolean) -> Unit,
    val onToggleHideStatusBar: (Boolean) -> Unit = {},
    val onToggleDynamicColor: (Boolean) -> Unit,
    val onSelectThemeContrast: (String) -> Unit,
    val onToggleReducedMotion: (Boolean) -> Unit,
    val onToggleHapticFeedback: (Boolean) -> Unit,
    val onSelectDefaultStartTab: (String) -> Unit,
    val onSelectAppLanguage: (String) -> Unit,
    val onSelectSvgDarkModeAdaptation: (String) -> Unit,
    val onSelectCodeTheme: (CodeTheme) -> Unit,
    val onChangeCodeFontSizeSp: (Int) -> Unit,
    val onToggleCodeWordWrapDefault: (Boolean) -> Unit,
    val onToggleOpenLinksInCustomTabs: (Boolean) -> Unit,
    val onToggleBackgroundSync: (Boolean) -> Unit,
    val onSelectBackgroundSyncInterval: (Int) -> Unit,
    val onToggleWorkingHoursEnabled: (Boolean) -> Unit = {},
    val onToggleWorkingHoursDay: (DayOfWeek) -> Unit = {},
    val onSelectWorkingHoursStartMinute: (Int) -> Unit = {},
    val onSelectWorkingHoursEndMinute: (Int) -> Unit = {},
    val onToggleDeferredDigest: (Boolean) -> Unit = {},
    val onToggleSecurityAlertsBypassWorkingHours: (Boolean) -> Unit = {},
    val onToggleAlertReason: (NotificationReason, Boolean) -> Unit = { _, _ -> },
    val onReplayPendingActions: () -> Unit,
    val onRetryFailedAction: (Long) -> Unit = {},
    val onRetryAllFailedActions: () -> Unit = {},
    val onDiscardOfflineAction: (Long) -> Unit = {},
    val onDiscardAllFailedActions: () -> Unit = {},
    val onSyncNow: () -> Unit,
    val onToggleDoh: (Boolean) -> Unit,
    val onToggleSniDisguise: (Boolean) -> Unit,
    val onRefreshDnsNodes: () -> Unit = {},
    val onToggleDnsOnlyMode: (Boolean) -> Unit = {},
    val onToggleDnsAutoRefresh: (Boolean) -> Unit = {},
    val onSelectDnsAutoRefreshInterval: (Int) -> Unit = {},
    val onCopyDnsNodeIps: (String, String) -> Unit = { _, _ -> },
    val onToggleBiometricLock: (Boolean) -> Unit,
    val onSelectBiometricTimeout: (Int) -> Unit,
    val onTogglePrivacyScreen: (Boolean) -> Unit,
    val onRefreshCacheStats: () -> Unit,
    val onClearCache: () -> Unit,
    val onOpenSavedReplies: () -> Unit,
    val onOpenAccountSwitcher: () -> Unit,
    val onSignOut: () -> Unit,
    val onOpenUrl: (String) -> Unit = {},
    val onToggleZenMode: (Boolean) -> Unit = {},
    val onToggleZenHideSocialMetrics: (Boolean) -> Unit = {},
    val onToggleZenMinimalistUi: (Boolean) -> Unit = {},
    val onToggleZenImmersiveReading: (Boolean) -> Unit = {},
    val onToggleZenFocusFiltering: (Boolean) -> Unit = {},
    val onApplyZenPreset: (ZenModeConfig) -> Unit = {},
    val onSavePendingTrackedPreset: suspend (TrackedFilter, TrackedItemKind) -> Unit = { _, _ -> },
    val onClearPendingTrackedPreset: suspend () -> Unit = {},
)
