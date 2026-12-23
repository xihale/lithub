package com.lithub.android.profile.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lithub.android.BuildConfig
import com.lithub.android.onboarding.OnboardingPermissionHelper
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.DnsHostSnapshot
import com.lithub.android.core.model.DnsNodeGroup
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.ZenModeConfig

@Composable
fun ZenModeSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val config = state.zenMode
    val selectedPreset = when (config) {
        ZenModeConfig.Default -> ZenModeConfig.Default
        ZenModeConfig.Reader -> ZenModeConfig.Reader
        ZenModeConfig.Off -> ZenModeConfig.Off
        else -> null
    }

    SettingsSubScreenScaffold(
        title = SettingsCategory.ZEN.title,
        onBack = onBack,
    ) {
        item(key = "zen-preview") {
            ZenModePreviewCard(config = config)
        }

        item(key = "zen-master") {
            SettingsGroupLabel(title = "Overview")
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.Zen,
                    title = "Zen Mode",
                    subtitle = "Calm, low-noise workspace that auto-hides the system status bar (swipe down to peek) and clears distractions",
                    checked = config.enabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleZenMode(checked)
                    },
                )
            }
        }

        item(key = "zen-pillars") {
            SettingsGroupLabel(title = "Focus pillars")
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.VisibilityOff,
                    title = "Hide social metrics",
                    subtitle = "Hide star, fork, watcher, and follower counts; replace numeric unread badges with a quiet dot",
                    checked = config.hideSocialMetrics,
                    enabled = config.enabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleZenHideSocialMetrics(checked)
                    },
                )


                SettingsToggleRow(
                    icon = LitHubIcons.Description,
                    title = "Minimalist UI",
                    subtitle = "Auto-hide headers on scroll down, streamline card metadata, and soften chip colors",
                    checked = config.minimalistUi,
                    enabled = config.enabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleZenMinimalistUi(checked)
                    },
                )


                SettingsToggleRow(
                    icon = LitHubIcons.Code,
                    title = "Immersive reading",
                    subtitle = "Collapse top and bottom chrome while reading code, diffs, issues, and PRs, with one-tap reveal",
                    checked = config.immersiveReading,
                    enabled = config.enabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleZenImmersiveReading(checked)
                    },
                )


                SettingsToggleRow(
                    icon = LitHubIcons.Inbox,
                    title = "Focus filtering",
                    subtitle = "Prioritize assigned, review-requested, and mentioned items while tucking lower-priority updates",
                    checked = config.focusFiltering,
                    enabled = config.enabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleZenFocusFiltering(checked)
                    },
                )
            }
        }

        item(key = "zen-presets") {
            SettingsGroupLabel(title = "Presets")
            SettingsGroupCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SettingsSegmentedRow<ZenModeConfig?>(
                        options = listOf(
                            ZenModeConfig.Default to "Full Zen",
                            ZenModeConfig.Reader to "Reader",
                            ZenModeConfig.Off to "Standard",
                        ),
                        selected = selectedPreset,
                        onSelect = { preset ->
                            if (preset != null) {
                                haptics.segmentTick()
                                callbacks.onApplyZenPreset(preset)
                            }
                        },
                    )
                    AnimatedVisibility(visible = config != ZenModeConfig.Default) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = {
                                    haptics.confirm()
                                    callbacks.onApplyZenPreset(ZenModeConfig.Default)
                                },
                            ) {
                                Text(
                                    text = "Restore default (Full Zen)",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppearanceSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors

    SettingsSubScreenScaffold(
        title = SettingsCategory.APPEARANCE.title,
        onBack = onBack,
    ) {
        item(key = "appearance-theme") {
            SettingsGroupLabel(title = "Theme & Display")
            SettingsGroupCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Color mode",
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                    SettingsSegmentedRow(
                        options = listOf(
                            ThemeMode.SYSTEM to "System",
                            ThemeMode.LIGHT to "Light",
                            ThemeMode.DARK to "Dark",
                        ),
                        selected = state.themeMode,
                        onSelect = { mode ->
                            haptics.segmentTick()
                            callbacks.onSelectTheme(mode)
                        },
                    )
                }


                val pureBlackSubtitle = if (state.themeMode == ThemeMode.LIGHT) {
                    "Uses true #000000 OLED surfaces when dark mode is active"
                } else {
                    "True #000000 black background with stepped dark OLED surfaces"
                }
                SettingsToggleRow(
                    icon = LitHubIcons.WbSunny,
                    title = "Pure Black (AMOLED)",
                    subtitle = pureBlackSubtitle,
                    checked = state.pureBlackDarkMode,
                    enabled = state.themeMode != ThemeMode.LIGHT,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onTogglePureBlackDarkMode(checked)
                    },
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsToggleRow(
                        icon = LitHubIcons.Star,
                        title = "Dynamic Color",
                        subtitle = "Match wallpaper palette using Material You",
                        checked = state.dynamicColor,
                        onCheckedChange = { checked ->
                            if (checked) haptics.toggleOn() else haptics.toggleOff()
                            callbacks.onToggleDynamicColor(checked)
                        },
                    )
                }

                SettingsToggleRow(
                    icon = LitHubIcons.VisibilityOff,
                    title = "Hide status bar",
                    subtitle = "Use the full screen area including the display cutout",
                    checked = state.hideStatusBar,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleHideStatusBar(checked)
                    },
                )
            }
        }

        item(key = "appearance-language-navigation") {
            SettingsGroupLabel(title = "Language & Navigation")
            SettingsGroupCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "App language",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    SettingsSegmentedRow(
                        options = listOf(
                            "" to "System",
                            "en" to "English",
                            "zh" to "中文",
                        ),
                        selected = when {
                            state.appLanguageTag.startsWith("zh", ignoreCase = true) -> "zh"
                            state.appLanguageTag.startsWith("en", ignoreCase = true) -> "en"
                            else -> ""
                        },
                        onSelect = { tag ->
                            haptics.segmentTick()
                            callbacks.onSelectAppLanguage(tag)
                        },
                    )
                }


                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Explore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Default start tab",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    SettingsSegmentedRow(
                        options = listOf(
                            UserPreferencesDataStore.START_TAB_TODAY to "Today",
                            UserPreferencesDataStore.START_TAB_INBOX to "Inbox",
                            UserPreferencesDataStore.START_TAB_EXPLORE to "Explore",
                            UserPreferencesDataStore.START_TAB_PROFILE to "Profile",
                        ),
                        selected = state.defaultStartTab.uppercase().let {
                            when (it) {
                                UserPreferencesDataStore.START_TAB_INBOX,
                                UserPreferencesDataStore.START_TAB_EXPLORE,
                                UserPreferencesDataStore.START_TAB_PROFILE,
                                -> it
                                else -> UserPreferencesDataStore.START_TAB_TODAY
                            }
                        },
                        onSelect = { tab ->
                            haptics.segmentTick()
                            callbacks.onSelectDefaultStartTab(tab)
                        },
                    )
                }
            }
        }

        item(key = "appearance-accessibility-interaction") {
            SettingsGroupLabel(title = "Contrast & Interaction")
            SettingsGroupCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Contrast level",
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                    SettingsSegmentedRow(
                        options = listOf(
                            UserPreferencesDataStore.CONTRAST_STANDARD to "Standard",
                            UserPreferencesDataStore.CONTRAST_MEDIUM to "Medium",
                            UserPreferencesDataStore.CONTRAST_HIGH to "High",
                        ),
                        selected = state.themeContrast.uppercase().let {
                            when (it) {
                                UserPreferencesDataStore.CONTRAST_MEDIUM,
                                UserPreferencesDataStore.CONTRAST_HIGH,
                                -> it
                                else -> UserPreferencesDataStore.CONTRAST_STANDARD
                            }
                        },
                        onSelect = { contrast ->
                            haptics.segmentTick()
                            callbacks.onSelectThemeContrast(contrast)
                        },
                    )
                }


                SettingsToggleRow(
                    icon = LitHubIcons.CheckCircleOutline,
                    title = "Haptic feedback",
                    subtitle = "Subtle tactile confirmation for switches, tabs, and actions",
                    checked = state.hapticFeedbackEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn()
                        callbacks.onToggleHapticFeedback(checked)
                    },
                )


                SettingsToggleRow(
                    icon = LitHubIcons.Pause,
                    title = "Reduced motion",
                    subtitle = "Minimize transitions and spring animations across the app",
                    checked = state.reducedMotionEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleReducedMotion(checked)
                    },
                )
            }
        }
    }
}

@Composable
fun ReadingSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors

    SettingsSubScreenScaffold(
        title = SettingsCategory.READING.title,
        onBack = onBack,
    ) {
        item(key = "reading-svg-adaptation") {
            SettingsGroupLabel(title = "SVG Dark-Mode Adaptation")
            SettingsGroupCard {
                val normalizedSvgMode = state.svgDarkModeAdaptation.uppercase().let {
                    when (it) {
                        UserPreferencesDataStore.SVG_ADAPTATION_SMART_INVERT,
                        UserPreferencesDataStore.SVG_ADAPTATION_OFF,
                        -> it
                        else -> UserPreferencesDataStore.SVG_ADAPTATION_AUTO
                    }
                }
                SettingsChoiceRow(
                    title = "Auto (Recommended)",
                    subtitle = "Rewrites forced-light README diagrams & dark strokes for dark mode while preserving colorful badges",
                    selected = normalizedSvgMode == UserPreferencesDataStore.SVG_ADAPTATION_AUTO,
                    onClick = {
                        haptics.segmentTick()
                        callbacks.onSelectSvgDarkModeAdaptation(UserPreferencesDataStore.SVG_ADAPTATION_AUTO)
                    },
                )
                SettingsChoiceRow(
                    title = "Smart Invert",
                    subtitle = "Applies hue-preserving luminance inversion for complex light-only SVGs in dark mode",
                    selected = normalizedSvgMode == UserPreferencesDataStore.SVG_ADAPTATION_SMART_INVERT,
                    onClick = {
                        haptics.segmentTick()
                        callbacks.onSelectSvgDarkModeAdaptation(UserPreferencesDataStore.SVG_ADAPTATION_SMART_INVERT)
                    },
                )
                SettingsChoiceRow(
                    title = "Off",
                    subtitle = "Render all README and Markdown SVGs exactly as authored",
                    selected = normalizedSvgMode == UserPreferencesDataStore.SVG_ADAPTATION_OFF,
                    onClick = {
                        haptics.segmentTick()
                        callbacks.onSelectSvgDarkModeAdaptation(UserPreferencesDataStore.SVG_ADAPTATION_OFF)
                    },
                )
                SettingsSvgAdaptationPreviewCard(
                    svgModeKey = normalizedSvgMode,
                )
            }
        }

        item(key = "reading-code-theme") {
            SettingsGroupLabel(title = "Code & Syntax Highlighting")
            SettingsGroupCard {
                SettingsCodePreviewCard(
                    codeTheme = state.codeTheme,
                    codeFontSizeSp = state.codeFontSizeSp,
                    wordWrap = state.codeWordWrapDefault,
                )
                CodeTheme.entries.forEach { theme ->
                    CodeThemeRow(
                        theme = theme,
                        selected = state.codeTheme == theme,
                        isDark = extended.isDark,
                        onClick = {
                            haptics.segmentTick()
                            callbacks.onSelectCodeTheme(theme)
                        },
                    )
                }


                val clampedFontSize = state.codeFontSizeSp.coerceIn(11, 18)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Code font size",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "${clampedFontSize}sp",
                            style = LitHubMetaTextStyle.tabularNumbers(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = clampedFontSize.toFloat(),
                        onValueChange = { value ->
                            val rounded = value.toInt().coerceIn(11, 18)
                            if (rounded != clampedFontSize) {
                                haptics.segmentTick()
                                callbacks.onChangeCodeFontSizeSp(rounded)
                            }
                        },
                        valueRange = 11f..18f,
                        steps = 6,
                    )
                }


                SettingsToggleRow(
                    icon = LitHubIcons.WrapText,
                    title = "Default code word wrap",
                    subtitle = "Wrap long lines by default in code viewer and diffs",
                    checked = state.codeWordWrapDefault,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleCodeWordWrapDefault(checked)
                    },
                )
            }
        }

        item(key = "reading-links") {
            SettingsGroupLabel(title = "External Links")
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.OpenInNew,
                    title = "Open links in Custom Tabs",
                    subtitle = "Open web links inside an in-app browser tab instead of leaving LitHub",
                    checked = state.openLinksInCustomTabs,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleOpenLinksInCustomTabs(checked)
                    },
                )
            }
        }
    }
}

@Composable
fun SyncSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var permissionStatus by remember(context) {
        mutableStateOf(OnboardingPermissionHelper.queryStatus(context))
    }
    var hasRequestedNotificationOnce by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionStatus = OnboardingPermissionHelper.queryStatus(context)
        if (granted) {
            haptics.confirm()
            if (!permissionStatus.notificationsGranted) {
                OnboardingPermissionHelper.openNotificationSettings(context)
            }
        } else {
            haptics.reject()
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        permissionStatus = OnboardingPermissionHelper.queryStatus(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionStatus = OnboardingPermissionHelper.queryStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val handleNotificationToggle: (Boolean) -> Unit = { checked ->
        if (checked) {
            haptics.toggleOn()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasRuntime = OnboardingPermissionHelper.hasRuntimeNotificationPermission(context)
                if (!hasRuntime) {
                    val activity = OnboardingPermissionHelper.findActivity(context)
                    val shouldShowRationale = activity != null &&
                        ActivityCompat.shouldShowRequestPermissionRationale(
                            activity,
                            Manifest.permission.POST_NOTIFICATIONS,
                        )
                    if (hasRequestedNotificationOnce && !shouldShowRationale) {
                        OnboardingPermissionHelper.openNotificationSettings(context)
                    } else {
                        hasRequestedNotificationOnce = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else if (!permissionStatus.notificationsGranted) {
                    OnboardingPermissionHelper.openNotificationSettings(context)
                }
            } else if (!permissionStatus.notificationsGranted) {
                OnboardingPermissionHelper.openNotificationSettings(context)
            }
        } else {
            haptics.toggleOff()
            if (permissionStatus.notificationsGranted) {
                OnboardingPermissionHelper.openNotificationSettings(context)
            }
        }
    }

    SettingsSubScreenScaffold(
        title = SettingsCategory.SYNC.title,
        onBack = onBack,
    ) {
        item(key = "sync-notifications") {
            SettingsGroupLabel(title = "Notifications")
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = if (permissionStatus.notificationsGranted) {
                        LitHubIcons.NotificationsNone
                    } else {
                        LitHubIcons.NotificationsOff
                    },
                    title = "Notifications",
                    subtitle = "Alerts for mentions, PR reviews, and downloads",
                    checked = permissionStatus.notificationsGranted,
                    onCheckedChange = handleNotificationToggle,
                )
                AnimatedVisibility(
                    visible = permissionStatus.supportsPromotedNotifications &&
                        permissionStatus.notificationsGranted,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    SettingsToggleRow(
                        icon = LitHubIcons.Sync,
                        title = "Live Updates",
                        subtitle = "Ongoing status bar progress for syncs and downloads",
                        checked = permissionStatus.promotedNotificationsGranted,
                        onCheckedChange = { checked ->
                            if (checked) haptics.toggleOn() else haptics.toggleOff()
                            OnboardingPermissionHelper.openPromotedNotificationSettings(context)
                        },
                    )
                }
                AnimatedVisibility(
                    visible = permissionStatus.promotedNotificationsUnavailableOnRom &&
                        permissionStatus.notificationsGranted,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    Text(
                        text = "Live Updates are not supported on this system",
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }

        item(key = "sync-schedule") {
            SettingsGroupLabel(title = "Background Sync")
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.Schedule,
                    title = "Background sync",
                    subtitle = "Periodically refresh notifications, PRs, and widgets in the background",
                    checked = state.backgroundSyncEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleBackgroundSync(checked)
                    },
                )
                AnimatedVisibility(
                    visible = state.backgroundSyncEnabled,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val committedIndex = remember(state.backgroundSyncIntervalMinutes) {
                            nearestSyncIntervalIndex(state.backgroundSyncIntervalMinutes)
                        }
                        SettingsMagneticDurationSliderRow(
                            title = "Sync interval",
                            stops = SYNC_INTERVAL_STOPS,
                            committedIndex = committedIndex,
                            onCommitIndex = { index ->
                                callbacks.onSelectBackgroundSyncInterval(SYNC_INTERVAL_STOPS[index].minutes)
                            },
                            accessibilityLabel = "Background sync interval",
                        )
                        SettingsToggleRow(
                            icon = LitHubIcons.Settings,
                            title = "Unrestricted battery",
                            subtitle = "Exempt LitHub from battery optimizations to keep scheduled sync reliable",
                            checked = permissionStatus.ignoringBatteryOptimizations,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    haptics.toggleOn()
                                    OnboardingPermissionHelper.requestIgnoreBatteryOptimizations(context)
                                } else {
                                    haptics.toggleOff()
                                    if (permissionStatus.ignoringBatteryOptimizations) {
                                        OnboardingPermissionHelper.openBatteryOptimizationSettings(context)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        item(key = "sync-actions") {
            SettingsGroupLabel(title = "Manual Sync & Offline Queue")
            SettingsGroupCard {
                val syncSubtitle =
                    "${state.cachedRepoCount} repos · ${state.cachedPrCount} PRs · ${state.unreadNotificationCount} unread"
                SettingsActionRow(
                    icon = LitHubIcons.Sync,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = if (state.isSyncing) "Syncing…" else "Sync now",
                    subtitle = syncSubtitle,
                    enabled = !state.isSyncing,
                    onClick = callbacks.onSyncNow,
                    trailing = if (state.isSyncing) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 1.8.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        null
                    },
                )


                val pendingSubtitle = when {
                    state.isReplayingPending -> "Replaying queued offline actions…"
                    state.pendingActionsCount == 0 -> "No pending offline actions"
                    state.pendingActionsCount == 1 -> "1 action waiting to sync"
                    else -> "${state.pendingActionsCount} actions waiting to sync"
                }
                SettingsActionRow(
                    icon = LitHubIcons.History,
                    iconTint = if (state.pendingActionsCount > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    title = "Replay pending actions",
                    subtitle = pendingSubtitle,
                    enabled = state.pendingActionsCount > 0 && !state.isReplayingPending,
                    onClick = callbacks.onReplayPendingActions,
                    trailing = when {
                        state.isReplayingPending -> {
                            {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 1.8.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        state.pendingActionsCount > 0 -> {
                            {
                                Surface(
                                    shape = RoundedCornerShape(0.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = "${state.pendingActionsCount}",
                                        style = LitHubMetaTextStyle.tabularNumbers().copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        else -> null
                    },
                )
            }
        }
    }
}

@Composable
fun NetworkSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors
    val snapshot = state.dnsSnapshot
    val fastlyHosts = remember(snapshot.hosts) {
        snapshot.hosts.filter { it.group == DnsNodeGroup.FASTLY_CDN }
    }
    val coreHosts = remember(snapshot.hosts) {
        snapshot.hosts.filter { it.group == DnsNodeGroup.GITHUB_CORE }
    }

    val refreshTimeLabel = remember(snapshot.lastRefreshedAtMs) {
        formatRelativeRefreshTime(snapshot.lastRefreshedAtMs)
    }

    val refreshSubtitle = when {
        snapshot.isRefreshing -> "Querying DoH and probing node latency…"
        state.dnsOnlyMode -> "$refreshTimeLabel · Encrypted DNS only (speed tests skipped)"
        else -> "$refreshTimeLabel · Resolve DNS and optimize GitHub & Fastly nodes"
    }

    SettingsSubScreenScaffold(
        title = SettingsCategory.NETWORK.title,
        onBack = onBack,
    ) {
        item(key = "network-node-updates") {
            SettingsGroupLabel(title = "Node Updates")
            SettingsGroupCard {
                SettingsActionRow(
                    icon = LitHubIcons.Sync,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = if (snapshot.isRefreshing) "Optimizing nodes…" else "Re-resolve & optimize",
                    subtitle = refreshSubtitle,
                    enabled = state.dohEnabled && !snapshot.isRefreshing,
                    onClick = {
                        haptics.confirm()
                        callbacks.onRefreshDnsNodes()
                    },
                    trailing = if (snapshot.isRefreshing) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 1.8.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        null
                    },
                )
                SettingsToggleRow(
                    icon = LitHubIcons.Language,
                    title = "DNS-only mode",
                    subtitle = "Skip speed tests and resolve all domains via encrypted DNS",
                    checked = state.dnsOnlyMode,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleDnsOnlyMode(checked)
                    },
                )
                SettingsToggleRow(
                    icon = LitHubIcons.Schedule,
                    title = "Auto refresh nodes",
                    subtitle = "Periodically re-resolve and probe preferred IPs in the background",
                    checked = state.dnsAutoRefreshEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleDnsAutoRefresh(checked)
                    },
                )
                AnimatedVisibility(
                    visible = state.dnsAutoRefreshEnabled,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    val committedIndex = remember(state.dnsAutoRefreshIntervalMinutes) {
                        nearestDnsRefreshIntervalIndex(state.dnsAutoRefreshIntervalMinutes)
                    }
                    SettingsMagneticDurationSliderRow(
                        title = "Refresh interval",
                        stops = DNS_REFRESH_INTERVAL_STOPS,
                        committedIndex = committedIndex,
                        onCommitIndex = { index ->
                            callbacks.onSelectDnsAutoRefreshInterval(DNS_REFRESH_INTERVAL_STOPS[index].minutes)
                        },
                        accessibilityLabel = "DNS node auto refresh interval",
                    )
                }
            }
        }

        if (fastlyHosts.isNotEmpty()) {
            item(key = "network-fastly-header") {
                val summary = buildNodeSummary(snapshot.fastlyBestIp, snapshot.fastlyBestRttMs)
                DnsSectionHeader(title = "Fastly CDN Nodes", summary = summary)
            }
            items(
                count = fastlyHosts.size,
                key = { index -> "fastly-${fastlyHosts[index].host}" },
            ) { index ->
                val hostSnap = fastlyHosts[index]
                DnsNodeCard(
                    hostSnapshot = hostSnap,
                    onClick = {
                        if (hostSnap.ips.isNotEmpty()) {
                            haptics.segmentTick()
                            callbacks.onCopyDnsNodeIps(hostSnap.host, hostSnap.ips.joinToString(", "))
                        }
                    },
                )
                if (index < fastlyHosts.lastIndex) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        if (coreHosts.isNotEmpty()) {
            item(key = "network-core-header") {
                val summary = buildNodeSummary(snapshot.coreBestIp, snapshot.coreBestRttMs)
                DnsSectionHeader(title = "GitHub Core Nodes", summary = summary)
            }
            items(
                count = coreHosts.size,
                key = { index -> "core-${coreHosts[index].host}" },
            ) { index ->
                val hostSnap = coreHosts[index]
                DnsNodeCard(
                    hostSnapshot = hostSnap,
                    onClick = {
                        if (hostSnap.ips.isNotEmpty()) {
                            haptics.segmentTick()
                            callbacks.onCopyDnsNodeIps(hostSnap.host, hostSnap.ips.joinToString(", "))
                        }
                    },
                )
                if (index < coreHosts.lastIndex) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        if (fastlyHosts.isEmpty() && coreHosts.isEmpty()) {
            item(key = "network-empty-nodes") {
                DnsSectionHeader(title = "Resolved Nodes", summary = null)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = LitHubCardShape,
                    color = LitHubTheme.extendedColors.cardSurface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "No node list yet",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Tap “Re-resolve & optimize” above to fetch DoH records and benchmark GitHub & Fastly nodes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item(key = "network-acceleration") {
            SettingsGroupLabel(title = "Network Acceleration")
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.Language,
                    title = "DNS over HTTPS (DoH)",
                    subtitle = "Resolve GitHub domains via AliDNS & DNSPod DoH to bypass DNS timeouts",
                    checked = state.dohEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleDoh(checked)
                    },
                )
                SettingsToggleRow(
                    icon = LitHubIcons.Key,
                    title = "SNI Optimization",
                    subtitle = "Omit TLS SNI for GitHub & Fastly domains while keeping strict certificate checks",
                    checked = state.sniDisguiseEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleSniDisguise(checked)
                    },
                )
            }
        }

        item(key = "network-endpoint") {
            SettingsGroupLabel(title = "Active GitHub Endpoint")
            SettingsGroupCard {
                SettingsInfoRow(
                    icon = LitHubIcons.Business,
                    title = "GitHub host",
                    value = state.activeHost.ifBlank { "github.com" },
                    subtitle = "Switch enterprise endpoints via Account Switcher",
                )
                SettingsInfoRow(
                    icon = LitHubIcons.DataObject,
                    title = "API endpoint",
                    value = state.activeApiBaseUrl.removePrefix("https://").trimEnd('/'),
                )
            }
        }

        item(key = "network-footer-note") {
            Text(
                text = "When using a proxy or VPN, set GitHub domains or this app to direct access for accurate IP optimization. Tap any domain card to copy its IP list.",
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
            )
        }
    }
}

private fun buildNodeSummary(ip: String?, rttMs: Long?): String? {
    if (ip.isNullOrBlank()) return null
    return if (rttMs != null) "$ip · ${rttMs}ms" else ip
}

@Composable
private fun DnsSectionHeader(
    title: String,
    summary: String?,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = extended.textTertiary,
            maxLines = 1,
        )
        if (!summary.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = summary,
                style = LitHubMetaTextStyle.copy(
                    fontFamily = LitHubMonoFamily,
                    fontSize = 11.5.sp,
                ).tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DnsNodeCard(
    hostSnapshot: DnsHostSnapshot,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val failedSet = remember(hostSnapshot.failedIps) { hostSnapshot.failedIps.toSet() }
    val allFailed = hostSnapshot.ips.isNotEmpty() && hostSnapshot.ips.all { it in failedSet }
    val ipLine = if (hostSnapshot.ips.isEmpty()) {
        "No IP resolved"
    } else {
        hostSnapshot.ips.joinToString(", ")
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        shape = LitHubCardShape,
        color = LitHubTheme.extendedColors.cardSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = hostSnapshot.host,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val badgeText = when {
                    allFailed -> "Timeout"
                    hostSnapshot.bestRttMs != null -> "${hostSnapshot.bestRttMs}ms"
                    else -> null
                }
                if (badgeText != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = badgeText,
                        style = LitHubMetaTextStyle.copy(
                            fontFamily = LitHubMonoFamily,
                            fontWeight = FontWeight.Medium,
                        ).tabularNumbers(),
                        color = if (allFailed) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = ipLine,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = LitHubMonoFamily,
                    lineHeight = 18.sp,
                ).tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (hostSnapshot.failedIps.isNotEmpty() && !allFailed) {
                Text(
                    text = "Deprioritized: ${hostSnapshot.failedIps.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = LitHubMonoFamily,
                    ),
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun PrivacySettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var supportsBiometricLock by remember(context) {
        mutableStateOf(OnboardingPermissionHelper.canUseBiometricLock(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        supportsBiometricLock = OnboardingPermissionHelper.canUseBiometricLock(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                supportsBiometricLock = OnboardingPermissionHelper.canUseBiometricLock(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    SettingsSubScreenScaffold(
        title = SettingsCategory.PRIVACY.title,
        onBack = onBack,
    ) {
        item(key = "privacy-app-lock") {
            SettingsGroupLabel(title = "App Lock")
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.Key,
                    title = "Biometric App Lock",
                    subtitle = if (supportsBiometricLock) {
                        "Require fingerprint, face, or device PIN after leaving the app"
                    } else {
                        "Set up a screen lock or biometric credential in system settings to enable"
                    },
                    checked = state.biometricLockEnabled,
                    enabled = supportsBiometricLock || state.biometricLockEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleBiometricLock(checked)
                    },
                )
                AnimatedVisibility(
                    visible = state.biometricLockEnabled,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    val committedIndex = remember(state.biometricLockTimeoutSeconds) {
                        nearestBiometricTimeoutIndex(state.biometricLockTimeoutSeconds)
                    }
                    SettingsMagneticDurationSliderRow(
                        title = "Lock timeout",
                        stops = BIOMETRIC_TIMEOUT_STOPS,
                        committedIndex = committedIndex,
                        onCommitIndex = { index ->
                            callbacks.onSelectBiometricTimeout(BIOMETRIC_TIMEOUT_STOPS[index].seconds)
                        },
                        accessibilityLabel = "Biometric lock timeout",
                    )
                }
            }
        }

        item(key = "privacy-screen-protection") {
            SettingsGroupLabel(title = "Screen Protection")
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.VisibilityOff,
                    title = "Privacy screen",
                    subtitle = "Hide app content in recents and block screenshots (FLAG_SECURE)",
                    checked = state.privacyScreenEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onTogglePrivacyScreen(checked)
                    },
                )
            }
        }
    }
}

@Composable
fun StorageSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()
    var showClearDialog by remember { mutableStateOf(false) }

    if (showClearDialog) {
        LitHubAlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear local cache?") },
            text = {
                Text(
                    "This removes cached HTTP responses, images, and offline repository snapshots " +
                        "(${SettingsFormatters.formatCacheBytes(state.cacheStorageStats.totalDiskBytes)}). " +
                        "Your signed-in accounts and preferences will be kept.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        haptics.segmentTick()
                        callbacks.onClearCache()
                    },
                ) {
                    Text("Clear", color = extended.coral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    SettingsSubScreenScaffold(
        title = SettingsCategory.STORAGE.title,
        onBack = onBack,
    ) {
        item(key = "storage-breakdown") {
            SettingsGroupLabel(title = "Cache Breakdown")
            SettingsGroupCard {
                SettingsInfoRow(
                    icon = LitHubIcons.FolderOpen,
                    title = "Total disk cache",
                    value = SettingsFormatters.formatCacheBytes(state.cacheStorageStats.totalDiskBytes),
                )
                SettingsInfoRow(
                    icon = LitHubIcons.Description,
                    title = "Image cache",
                    value = SettingsFormatters.formatCacheBytes(state.cacheStorageStats.imageCacheBytes),
                )
                SettingsInfoRow(
                    icon = LitHubIcons.Download,
                    title = "HTTP cache",
                    value = SettingsFormatters.formatCacheBytes(state.cacheStorageStats.httpCacheBytes),
                )
                SettingsInfoRow(
                    icon = LitHubIcons.DataObject,
                    title = "In-memory entries",
                    value = "${state.cacheStorageStats.memoryEntryCount}",
                    subtitle = "${state.cachedRepoCount} cached repos · ${state.cachedPrCount} cached PRs",
                )
            }
        }

        item(key = "storage-actions") {
            SettingsGroupLabel(title = "Maintenance")
            SettingsGroupCard {
                SettingsActionRow(
                    icon = LitHubIcons.DeleteOutline,
                    iconTint = extended.coral,
                    title = "Clear local cache",
                    titleColor = extended.coral,
                    subtitle = "Free disk space without signing out",
                    onClick = { showClearDialog = true },
                )
                SettingsActionRow(
                    icon = LitHubIcons.Sync,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "Refresh storage stats",
                    subtitle = "Recalculate current disk and memory usage",
                    onClick = {
                        haptics.segmentTick()
                        callbacks.onRefreshCacheStats()
                    },
                )
            }
        }
    }
}

@Composable
fun AccountsSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors

    SettingsSubScreenScaffold(
        title = SettingsCategory.ACCOUNTS.title,
        onBack = onBack,
    ) {
        item(key = "accounts-manage") {
            SettingsGroupLabel(title = "GitHub Accounts")
            SettingsGroupCard {
                val accountSubtitle = buildString {
                    if (!state.activeAccountLogin.isNullOrBlank()) {
                        append("@${state.activeAccountLogin}")
                    }
                    if (state.accountCount > 1) {
                        if (isNotEmpty()) append(" · ")
                        append("${state.accountCount} accounts")
                    }
                }.ifBlank { "Manage signed-in accounts" }

                SettingsActionRow(
                    icon = LitHubIcons.Person,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "Switch or add account",
                    subtitle = accountSubtitle,
                    onClick = callbacks.onOpenAccountSwitcher,
                    trailing = {
                        Icon(
                            imageVector = LitHubIcons.ChevronRight,
                            contentDescription = null,
                            tint = extended.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }

        item(key = "accounts-saved-replies") {
            SettingsGroupLabel(title = "Saved Replies")
            SettingsGroupCard {
                val replySubtitle = when (state.savedRepliesCount) {
                    0 -> "Saved on this device · None yet"
                    1 -> "Saved on this device · 1 reply"
                    else -> "Saved on this device · ${state.savedRepliesCount} replies"
                }
                SettingsActionRow(
                    icon = LitHubIcons.ChatBubbleOutline,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "Local saved replies",
                    subtitle = replySubtitle,
                    onClick = callbacks.onOpenSavedReplies,
                    trailing = {
                        Icon(
                            imageVector = LitHubIcons.ChevronRight,
                            contentDescription = null,
                            tint = extended.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }

        item(key = "accounts-session") {
            SettingsGroupLabel(title = "Session")
            SettingsGroupCard {
                SettingsActionRow(
                    icon = LitHubIcons.Logout,
                    iconTint = extended.coral,
                    title = "Sign out",
                    titleColor = extended.coral,
                    subtitle = state.activeAccountLogin?.let { "Sign out of @$it" },
                    onClick = callbacks.onSignOut,
                )
            }
        }
    }
}

@Composable
fun AboutSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors

    SettingsSubScreenScaffold(
        title = SettingsCategory.ABOUT.title,
        onBack = onBack,
    ) {
        item(key = "about-app") {
            SettingsGroupLabel(title = "Application")
            SettingsGroupCard {
                SettingsInfoRow(
                    icon = LitHubIcons.Settings,
                    title = "Version",
                    value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                )
                SettingsInfoRow(
                    icon = LitHubIcons.BugReport,
                    title = "Build type",
                    value = BuildConfig.BUILD_TYPE,
                )
                SettingsInfoRow(
                    icon = LitHubIcons.Code,
                    title = "Android runtime",
                    value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                )
                SettingsInfoRow(
                    icon = LitHubIcons.Business,
                    title = "Active endpoint",
                    value = state.activeHost.ifBlank { "github.com" },
                )
            }
        }

        item(key = "about-links") {
            SettingsGroupLabel(title = "Links")
            SettingsGroupCard {
                SettingsActionRow(
                    icon = LitHubIcons.OpenInNew,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "GitHub Status",
                    subtitle = "https://www.githubstatus.com",
                    onClick = { callbacks.onOpenUrl("https://www.githubstatus.com") },
                    trailing = {
                        Icon(
                            imageVector = LitHubIcons.ChevronRight,
                            contentDescription = null,
                            tint = extended.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}
