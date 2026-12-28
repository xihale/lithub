package com.lithub.android.profile.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import com.lithub.android.R
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.litHubMinTouchTarget
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubAnimatedVisibility
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.DnsHostSnapshot
import com.lithub.android.core.model.DnsNodeGroup
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.WorkingHoursConfig
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.onboarding.OnboardingPermissionHelper
import com.lithub.android.profile.signOutConfirmationContent
import com.lithub.android.worker.LitHubSyncWorker
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.DayOfWeek
import java.time.Instant

@Composable
fun ZenModeSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val config = state.zenMode
    val selectedPreset =
        when (config) {
            ZenModeConfig.Default -> ZenModeConfig.Default
            ZenModeConfig.Reader -> ZenModeConfig.Reader
            ZenModeConfig.Off -> ZenModeConfig.Off
            else -> null
        }

    SettingsSubScreenScaffold(
        title = stringResource(SettingsCategory.ZEN.titleRes),
        onBack = onBack,
    ) {
        item(key = "zen-preview") {
            ZenModePreviewCard(config = config)
        }

        item(key = "zen-master") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_overview))
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.Zen,
                    title = stringResource(R.string.settings_cat_zen_title),
                    subtitle = stringResource(R.string.settings_zen_toggle_desc),
                    checked = config.enabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleZenMode(checked)
                    },
                )
            }
        }

        item(key = "zen-pillars") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_focus_pillars))
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.VisibilityOff,
                    title = stringResource(R.string.settings_zen_hide_social_title),
                    subtitle = stringResource(R.string.settings_zen_hide_social_desc),
                    checked = config.hideSocialMetrics,
                    enabled = config.enabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleZenHideSocialMetrics(checked)
                    },
                )

                SettingsToggleRow(
                    icon = LitHubIcons.Description,
                    title = stringResource(R.string.settings_zen_minimalist_title),
                    subtitle = stringResource(R.string.settings_zen_minimalist_desc),
                    checked = config.minimalistUi,
                    enabled = config.enabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleZenMinimalistUi(checked)
                    },
                )

                SettingsToggleRow(
                    icon = LitHubIcons.Code,
                    title = stringResource(R.string.settings_zen_immersive_title),
                    subtitle = stringResource(R.string.settings_zen_immersive_desc),
                    checked = config.immersiveReading,
                    enabled = config.enabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleZenImmersiveReading(checked)
                    },
                )

                SettingsToggleRow(
                    icon = LitHubIcons.Inbox,
                    title = stringResource(R.string.settings_zen_focus_title),
                    subtitle = stringResource(R.string.settings_zen_focus_desc),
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
            SettingsGroupLabel(title = stringResource(R.string.settings_section_presets))
            SettingsGroupCard {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LitHubSegmentedControl<ZenModeConfig?>(
                        options =
                            listOf(
                                ZenModeConfig.Default to stringResource(R.string.settings_zen_preset_full),
                                ZenModeConfig.Reader to stringResource(R.string.settings_zen_preset_reader),
                                ZenModeConfig.Off to stringResource(R.string.settings_zen_preset_standard),
                            ),
                        selected = selectedPreset,
                        onSelect = { preset ->
                            if (preset != null) {
                                callbacks.onApplyZenPreset(preset)
                            }
                        },
                    )
                    LitHubAnimatedVisibility(visible = config != ZenModeConfig.Default) {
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
                                    text = stringResource(R.string.settings_zen_restore_default),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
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
fun AppearanceAndReadingSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors

    SettingsSubScreenScaffold(
        title = stringResource(SettingsCategory.APPEARANCE_READING.titleRes),
        onBack = onBack,
    ) {
        item(key = "appearance-theme") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_theme_display))
            SettingsGroupCard {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_color_mode_label),
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                    LitHubSegmentedControl(
                        options =
                            listOf(
                                ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                                ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                                ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                            ),
                        selected = state.themeMode,
                        onSelect = callbacks.onSelectTheme,
                    )
                }

                val pureBlackSubtitle =
                    if (state.themeMode == ThemeMode.LIGHT) {
                        stringResource(R.string.settings_pure_black_light_desc)
                    } else {
                        stringResource(R.string.settings_pure_black_dark_desc)
                    }
                SettingsToggleRow(
                    icon = LitHubIcons.WbSunny,
                    title = stringResource(R.string.settings_pure_black_title),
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
                        title = stringResource(R.string.settings_dynamic_color_title),
                        subtitle = stringResource(R.string.settings_dynamic_color_desc),
                        checked = state.dynamicColor,
                        onCheckedChange = { checked ->
                            if (checked) haptics.toggleOn() else haptics.toggleOff()
                            callbacks.onToggleDynamicColor(checked)
                        },
                    )
                }

                SettingsToggleRow(
                    icon = LitHubIcons.VisibilityOff,
                    title = stringResource(R.string.settings_hide_status_bar_title),
                    subtitle = stringResource(R.string.settings_hide_status_bar_desc),
                    checked = state.hideStatusBar,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleHideStatusBar(checked)
                    },
                )
            }
        }

        item(key = "reading-code-theme") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_code_reading))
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
                    modifier =
                        Modifier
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
                                text = stringResource(R.string.settings_code_text_size),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = SettingsFormatters.codeFontSizeLabel(clampedFontSize),
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    val sliderState =
                        remember {
                            SliderState(
                                clampedFontSize.toFloat(),
                                CODE_FONT_SIZE_SLIDER_STEPS,
                                CODE_FONT_SIZE_MIN_SP.toFloat()..CODE_FONT_SIZE_MAX_SP.toFloat(),
                            )
                        }
                    LaunchedEffect(clampedFontSize) {
                        val target = clampedFontSize.toFloat()
                        if (sliderState.value != target) {
                            sliderState.value = target
                        }
                    }
                    Slider(
                        state = sliderState,
                        onValueChange = { value ->
                            val rounded = value.toInt().coerceIn(11, 18)
                            if (rounded != clampedFontSize) {
                                haptics.segmentTick()
                                callbacks.onChangeCodeFontSizeSp(rounded)
                            }
                        },
                    )
                }

                SettingsToggleRow(
                    icon = LitHubIcons.WrapText,
                    title = stringResource(R.string.settings_code_word_wrap_title),
                    subtitle = stringResource(R.string.settings_code_word_wrap_desc),
                    checked = state.codeWordWrapDefault,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleCodeWordWrapDefault(checked)
                    },
                )
            }
        }

        item(key = "reading-diagram-adaptation") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_svg_adaptation))
            SettingsGroupCard {
                val normalizedSvgMode =
                    state.svgDarkModeAdaptation.uppercase().let {
                        when (it) {
                            UserPreferencesDataStore.SVG_ADAPTATION_SMART_INVERT,
                            UserPreferencesDataStore.SVG_ADAPTATION_OFF,
                            -> it
                            else -> UserPreferencesDataStore.SVG_ADAPTATION_AUTO
                        }
                    }
                SettingsChoiceRow(
                    title = stringResource(R.string.settings_svg_auto_recommended),
                    subtitle = stringResource(R.string.settings_svg_auto_desc),
                    selected = normalizedSvgMode == UserPreferencesDataStore.SVG_ADAPTATION_AUTO,
                    onClick = {
                        haptics.segmentTick()
                        callbacks.onSelectSvgDarkModeAdaptation(UserPreferencesDataStore.SVG_ADAPTATION_AUTO)
                    },
                )
                SettingsChoiceRow(
                    title = stringResource(R.string.settings_svg_smart_invert),
                    subtitle = stringResource(R.string.settings_svg_smart_invert_desc),
                    selected = normalizedSvgMode == UserPreferencesDataStore.SVG_ADAPTATION_SMART_INVERT,
                    onClick = {
                        haptics.segmentTick()
                        callbacks.onSelectSvgDarkModeAdaptation(UserPreferencesDataStore.SVG_ADAPTATION_SMART_INVERT)
                    },
                )
                SettingsChoiceRow(
                    title = stringResource(R.string.common_off),
                    subtitle = stringResource(R.string.settings_svg_off_desc),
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

        item(key = "appearance-language-navigation") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_language_navigation))
            SettingsGroupCard {
                Column(
                    modifier =
                        Modifier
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
                            text = stringResource(R.string.settings_app_language_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    LitHubSegmentedControl(
                        options =
                            listOf(
                                "" to stringResource(R.string.settings_language_system),
                                "en" to stringResource(R.string.settings_language_english),
                                "zh" to "中文",
                            ),
                        selected =
                            when {
                                state.appLanguageTag.startsWith("zh", ignoreCase = true) -> "zh"
                                state.appLanguageTag.startsWith("en", ignoreCase = true) -> "en"
                                else -> ""
                            },
                        onSelect = callbacks.onSelectAppLanguage,
                    )
                }

                Column(
                    modifier =
                        Modifier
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
                            text = stringResource(R.string.settings_default_start_tab_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    LitHubSegmentedControl(
                        options =
                            listOf(
                                UserPreferencesDataStore.START_TAB_TODAY to stringResource(R.string.nav_today),
                                UserPreferencesDataStore.START_TAB_INBOX to stringResource(R.string.nav_inbox),
                                UserPreferencesDataStore.START_TAB_EXPLORE to stringResource(R.string.nav_explore),
                                UserPreferencesDataStore.START_TAB_PROFILE to stringResource(R.string.nav_profile),
                            ),
                        selected =
                            state.defaultStartTab.uppercase().let {
                                when (it) {
                                    UserPreferencesDataStore.START_TAB_INBOX,
                                    UserPreferencesDataStore.START_TAB_EXPLORE,
                                    UserPreferencesDataStore.START_TAB_PROFILE,
                                    -> it
                                    else -> UserPreferencesDataStore.START_TAB_TODAY
                                }
                            },
                        onSelect = callbacks.onSelectDefaultStartTab,
                    )
                }

                SettingsToggleRow(
                    icon = LitHubIcons.OpenInNew,
                    title = stringResource(R.string.settings_custom_tabs_title),
                    subtitle = stringResource(R.string.settings_custom_tabs_desc),
                    checked = state.openLinksInCustomTabs,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleOpenLinksInCustomTabs(checked)
                    },
                )
            }
        }

        item(key = "appearance-accessibility-interaction") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_contrast_interaction))
            SettingsGroupCard {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_contrast_level_label),
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                    LitHubSegmentedControl(
                        options =
                            listOf(
                                UserPreferencesDataStore.CONTRAST_STANDARD to
                                    stringResource(R.string.settings_contrast_standard),
                                UserPreferencesDataStore.CONTRAST_MEDIUM to
                                    stringResource(R.string.settings_contrast_medium),
                                UserPreferencesDataStore.CONTRAST_HIGH to
                                    stringResource(R.string.settings_contrast_high),
                            ),
                        selected =
                            state.themeContrast.uppercase().let {
                                when (it) {
                                    UserPreferencesDataStore.CONTRAST_MEDIUM,
                                    UserPreferencesDataStore.CONTRAST_HIGH,
                                    -> it
                                    else -> UserPreferencesDataStore.CONTRAST_STANDARD
                                }
                            },
                        onSelect = callbacks.onSelectThemeContrast,
                    )
                }

                SettingsToggleRow(
                    icon = LitHubIcons.CheckCircleOutline,
                    title = stringResource(R.string.settings_haptic_feedback_title),
                    subtitle = stringResource(R.string.settings_haptic_feedback_desc),
                    checked = state.hapticFeedbackEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn()
                        callbacks.onToggleHapticFeedback(checked)
                    },
                )

                SettingsToggleRow(
                    icon = LitHubIcons.Pause,
                    title = stringResource(R.string.settings_reduced_motion_title),
                    subtitle = stringResource(R.string.settings_reduced_motion_desc),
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
fun SyncAndStorageSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var cacheDetailsExpanded by rememberSaveable { mutableStateOf(false) }

    if (showClearDialog) {
        LitHubDestructiveConfirmDialog(
            title = stringResource(R.string.settings_clear_cache_dialog_title),
            message =
                stringResource(
                    R.string.settings_clear_cache_dialog_message,
                    SettingsFormatters.formatCacheBytes(state.cacheStorageStats.totalDiskBytes),
                ),
            confirmLabel = stringResource(R.string.settings_clear_cache_confirm),
            onConfirm = {
                showClearDialog = false
                callbacks.onClearCache()
            },
            onDismiss = { showClearDialog = false },
        )
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var permissionStatus by remember(context) {
        mutableStateOf(OnboardingPermissionHelper.queryStatus(context))
    }
    var hasRequestedNotificationOnce by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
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
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    permissionStatus = OnboardingPermissionHelper.queryStatus(context)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val handleNotificationClick: () -> Unit = {
        haptics.segmentTick()
        if (!permissionStatus.notificationsGranted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasRuntime = OnboardingPermissionHelper.hasRuntimeNotificationPermission(context)
                if (!hasRuntime) {
                    val activity = OnboardingPermissionHelper.findActivity(context)
                    val shouldShowRationale =
                        activity != null &&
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
                } else {
                    OnboardingPermissionHelper.openNotificationSettings(context)
                }
            } else {
                OnboardingPermissionHelper.openNotificationSettings(context)
            }
        } else {
            OnboardingPermissionHelper.openNotificationSettings(context)
        }
    }

    var editingTimeTarget by rememberSaveable { mutableStateOf<String?>(null) }

    SettingsSubScreenScaffold(
        title = stringResource(SettingsCategory.SYNC_STORAGE.titleRes),
        onBack = onBack,
    ) {
        item(key = "sync-notifications") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_notifications))
            SettingsGroupCard {
                SettingsActionRow(
                    icon =
                        if (permissionStatus.notificationsGranted) {
                            LitHubIcons.NotificationsNone
                        } else {
                            LitHubIcons.NotificationsOff
                        },
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = stringResource(R.string.settings_section_notifications),
                    subtitle = stringResource(R.string.settings_notifications_desc),
                    onClick = handleNotificationClick,
                    trailing = {
                        SystemPermissionStatusTrailing(
                            statusText =
                                stringResource(
                                    if (permissionStatus.notificationsGranted) {
                                        R.string.settings_permission_allowed
                                    } else {
                                        R.string.common_off
                                    },
                                ),
                            isEnabled = permissionStatus.notificationsGranted,
                        )
                    },
                )
                AnimatedVisibility(
                    visible =
                        permissionStatus.supportsPromotedNotifications &&
                            permissionStatus.notificationsGranted,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    SettingsActionRow(
                        icon = LitHubIcons.Sync,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = stringResource(R.string.settings_live_updates_title),
                        subtitle = stringResource(R.string.settings_live_updates_desc),
                        onClick = {
                            haptics.segmentTick()
                            OnboardingPermissionHelper.openPromotedNotificationSettings(context)
                        },
                        trailing = {
                            SystemPermissionStatusTrailing(
                                statusText =
                                    stringResource(
                                        if (permissionStatus.promotedNotificationsGranted) {
                                            R.string.settings_permission_allowed
                                        } else {
                                            R.string.common_off
                                        },
                                    ),
                                isEnabled = permissionStatus.promotedNotificationsGranted,
                            )
                        },
                    )
                }
                AnimatedVisibility(
                    visible =
                        permissionStatus.promotedNotificationsUnavailableOnRom &&
                            permissionStatus.notificationsGranted,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    Text(
                        text = stringResource(R.string.settings_live_updates_unsupported),
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }

        item(key = "sync-schedule") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_background_sync))
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.Schedule,
                    title = stringResource(R.string.settings_background_sync_title),
                    subtitle = stringResource(R.string.settings_background_sync_desc),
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
                        val committedIndex =
                            remember(state.backgroundSyncIntervalMinutes) {
                                nearestSyncIntervalIndex(state.backgroundSyncIntervalMinutes)
                            }
                        SettingsMagneticDurationSliderRow(
                            title = stringResource(R.string.settings_sync_interval_title),
                            stops = SYNC_INTERVAL_STOPS,
                            committedIndex = committedIndex,
                            onCommitIndex = { index ->
                                callbacks.onSelectBackgroundSyncInterval(SYNC_INTERVAL_STOPS[index].minutes)
                            },
                            accessibilityLabel = stringResource(R.string.settings_sync_interval_cd),
                        )
                        SettingsActionRow(
                            icon = LitHubIcons.Settings,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            title = stringResource(R.string.settings_battery_title),
                            subtitle = stringResource(R.string.settings_battery_desc),
                            onClick = {
                                haptics.segmentTick()
                                if (permissionStatus.ignoringBatteryOptimizations) {
                                    OnboardingPermissionHelper.openBatteryOptimizationSettings(context)
                                } else {
                                    OnboardingPermissionHelper.requestIgnoreBatteryOptimizations(context)
                                }
                            },
                            trailing = {
                                SystemPermissionStatusTrailing(
                                    statusText =
                                        stringResource(
                                            if (permissionStatus.ignoringBatteryOptimizations) {
                                                R.string.settings_battery_unrestricted
                                            } else {
                                                R.string.settings_battery_optimized
                                            },
                                        ),
                                    isEnabled = permissionStatus.ignoringBatteryOptimizations,
                                )
                            },
                        )
                    }
                }
            }
        }

        item(key = "sync-working-hours") {
            val workingHours = state.workingHours
            val startText = WorkingHoursConfig.formatMinuteOfDay(workingHours.startMinuteOfDay)
            val endText = WorkingHoursConfig.formatMinuteOfDay(workingHours.endMinuteOfDay)
            val workingHoursSubtitle =
                if (workingHours.enabled) {
                    if (workingHours.activeDays.isEmpty()) {
                        stringResource(R.string.settings_working_hours_days_empty)
                    } else {
                        "${formatActiveDaysSummary(workingHours.activeDays)} · $startText–$endText"
                    }
                } else {
                    stringResource(R.string.settings_working_hours_desc)
                }

            SettingsGroupLabel(title = stringResource(R.string.settings_section_working_hours))
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.Schedule,
                    title = stringResource(R.string.settings_working_hours_title),
                    subtitle = workingHoursSubtitle,
                    checked = workingHours.enabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleWorkingHoursEnabled(checked)
                    },
                )
                AnimatedVisibility(
                    visible = workingHours.enabled,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_working_hours_days_label),
                                style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.Medium),
                                color = extended.textTertiary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                WorkingHoursConfig.ORDERED_DAYS.forEach { day ->
                                    val selected = day in workingHours.activeDays
                                    WorkingHoursDayChip(
                                        label = dayOfWeekShortLabel(day),
                                        selected = selected,
                                        onClick = {
                                            if (selected) haptics.toggleOff() else haptics.toggleOn()
                                            callbacks.onToggleWorkingHoursDay(day)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            if (workingHours.activeDays.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.settings_working_hours_days_empty),
                                    style = LitHubMetaTextStyle,
                                    color = extended.textTertiary,
                                )
                            }
                        }

                        SettingsActionRow(
                            icon = LitHubIcons.Schedule,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            title = stringResource(R.string.settings_working_hours_start_title),
                            onClick = { editingTimeTarget = "start" },
                            trailing = {
                                Text(
                                    text = startText,
                                    style = LitHubMetaTextStyle.tabularNumbers().copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            },
                        )

                        SettingsActionRow(
                            icon = LitHubIcons.Schedule,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            title = stringResource(R.string.settings_working_hours_end_title),
                            onClick = { editingTimeTarget = "end" },
                            trailing = {
                                Text(
                                    text = endText,
                                    style = LitHubMetaTextStyle.tabularNumbers().copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            },
                        )

                        SettingsToggleRow(
                            icon = LitHubIcons.Inbox,
                            title = stringResource(R.string.settings_working_hours_deferred_digest_title),
                            subtitle = stringResource(R.string.settings_working_hours_deferred_digest_desc),
                            checked = workingHours.deferredDigestEnabled,
                            onCheckedChange = { checked ->
                                if (checked) haptics.toggleOn() else haptics.toggleOff()
                                callbacks.onToggleDeferredDigest(checked)
                            },
                        )

                        SettingsToggleRow(
                            icon = LitHubIcons.NotificationsNone,
                            title = stringResource(R.string.settings_working_hours_security_bypass_title),
                            subtitle = stringResource(R.string.settings_working_hours_security_bypass_desc),
                            checked = workingHours.securityAlertsBypassWorkingHours,
                            onCheckedChange = { checked ->
                                if (checked) haptics.toggleOn() else haptics.toggleOff()
                                callbacks.onToggleSecurityAlertsBypassWorkingHours(checked)
                            },
                        )
                    }
                }
            }
        }

        item(key = "sync-alert-reasons") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_alert_reasons))
            SettingsGroupCard {
                Text(
                    text = stringResource(R.string.settings_alert_reasons_helper),
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                WorkingHoursConfig.CONFIGURABLE_ALERT_REASONS.forEach { reason ->
                    val checked = reason in state.alertReasons
                    SettingsToggleRow(
                        icon = if (checked) LitHubIcons.NotificationsNone else LitHubIcons.NotificationsOff,
                        title = LitHubSyncWorker.reasonLabel(reason),
                        subtitle = alertReasonDescription(reason),
                        checked = checked,
                        onCheckedChange = { isEnabled ->
                            if (isEnabled) haptics.toggleOn() else haptics.toggleOff()
                            callbacks.onToggleAlertReason(reason, isEnabled)
                        },
                    )
                }
            }
        }

        item(key = "sync-actions") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_manual_sync))
            SettingsGroupCard {
                val syncSubtitle =
                    stringResource(
                        R.string.settings_manual_sync_subtitle,
                        state.cachedRepoCount,
                        state.cachedPrCount,
                        state.unreadNotificationCount,
                    )
                SettingsActionRow(
                    icon = LitHubIcons.Sync,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title =
                        stringResource(if (state.isSyncing) R.string.settings_syncing else R.string.settings_sync_now),
                    subtitle = syncSubtitle,
                    enabled = !state.isSyncing,
                    onClick = callbacks.onSyncNow,
                    trailing =
                        if (state.isSyncing) {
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

                val pendingSubtitle =
                    when {
                        state.isReplayingPending -> stringResource(R.string.settings_offline_replaying)
                        state.pendingActionsCount == 0 && state.failedActionsCount == 0 ->
                            stringResource(R.string.settings_offline_none)
                        else ->
                            buildList {
                                if (state.pendingActionsCount > 0) {
                                    add(
                                        stringResource(
                                            R.string.settings_summary_pending_count,
                                            state.pendingActionsCount,
                                        ),
                                    )
                                }
                                if (state.failedActionsCount > 0) {
                                    add(
                                        pluralStringResource(
                                            R.plurals.settings_offline_failed_attention,
                                            state.failedActionsCount,
                                            state.failedActionsCount,
                                        ),
                                    )
                                }
                            }.joinToString(" · ")
                    }
                SettingsActionRow(
                    icon = LitHubIcons.History,
                    iconTint =
                        when {
                            state.failedActionsCount > 0 -> MaterialTheme.colorScheme.error
                            state.pendingActionsCount > 0 -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    title = stringResource(R.string.settings_replay_pending),
                    subtitle = pendingSubtitle,
                    enabled = state.pendingActionsCount > 0 && !state.isReplayingPending,
                    onClick = callbacks.onReplayPendingActions,
                    trailing =
                        when {
                            state.isReplayingPending -> {
                                {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 1.8.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            state.pendingActionsCount > 0 || state.failedActionsCount > 0 -> {
                                {
                                    OfflineQueueCountBadges(
                                        pendingCount = state.pendingActionsCount,
                                        failedCount = state.failedActionsCount,
                                    )
                                }
                            }
                            else -> null
                        },
                )
            }
        }

        if (state.offlineQueueActions.isNotEmpty()) {
            item(key = "offline-queue-recovery") {
                OfflineQueueRecoverySection(
                    actions = state.offlineQueueActions,
                    failedCount = state.failedActionsCount,
                    isReplaying = state.isReplayingPending,
                    onRetryFailedAction = callbacks.onRetryFailedAction,
                    onRetryAllFailedActions = callbacks.onRetryAllFailedActions,
                    onDiscardOfflineAction = callbacks.onDiscardOfflineAction,
                    onDiscardAllFailedActions = callbacks.onDiscardAllFailedActions,
                )
            }
        }

        item(key = "storage-summary") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_storage))
            SettingsGroupCard {
                SettingsInfoRow(
                    icon = LitHubIcons.FolderOpen,
                    title = stringResource(R.string.settings_total_disk_cache),
                    value = SettingsFormatters.formatCacheBytes(state.cacheStorageStats.totalDiskBytes),
                    subtitle =
                        stringResource(
                            R.string.settings_in_memory_subtitle,
                            state.cachedRepoCount,
                            state.cachedPrCount,
                        ),
                )
                SettingsActionRow(
                    icon = LitHubIcons.DeleteOutline,
                    iconTint = extended.coral,
                    title = stringResource(R.string.settings_clear_cache_title),
                    titleColor = extended.coral,
                    subtitle = stringResource(R.string.settings_clear_cache_desc),
                    onClick = { showClearDialog = true },
                )
            }
        }

        item(key = "storage-details-disclosure") {
            Spacer(modifier = Modifier.height(12.dp))
            LitHubZenDisclosureRow(
                label = stringResource(R.string.settings_cache_details),
                expanded = cacheDetailsExpanded,
                onToggle = {
                    haptics.segmentTick()
                    cacheDetailsExpanded = !cacheDetailsExpanded
                },
                pillContainer = true,
            )
            AnimatedVisibility(
                visible = cacheDetailsExpanded,
                enter = LitHubMotion.expandEnter(),
                exit = LitHubMotion.collapseExit(),
            ) {
                SettingsGroupCard {
                    SettingsInfoRow(
                        icon = LitHubIcons.Description,
                        title = stringResource(R.string.settings_image_cache),
                        value = SettingsFormatters.formatCacheBytes(state.cacheStorageStats.imageCacheBytes),
                    )
                    SettingsInfoRow(
                        icon = LitHubIcons.Download,
                        title = stringResource(R.string.settings_http_cache),
                        value = SettingsFormatters.formatCacheBytes(state.cacheStorageStats.httpCacheBytes),
                    )
                    SettingsInfoRow(
                        icon = LitHubIcons.DataObject,
                        title = stringResource(R.string.settings_active_memory_cache),
                        value =
                            pluralStringResource(
                                R.plurals.settings_memory_cache_items,
                                state.cacheStorageStats.memoryEntryCount,
                                state.cacheStorageStats.memoryEntryCount,
                            ),
                    )
                    SettingsActionRow(
                        icon = LitHubIcons.Sync,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = stringResource(R.string.settings_refresh_storage_title),
                        subtitle = stringResource(R.string.settings_refresh_storage_desc),
                        onClick = {
                            haptics.segmentTick()
                            callbacks.onRefreshCacheStats()
                        },
                    )
                }
            }
        }
    }

    if (editingTimeTarget != null) {
        val isStart = editingTimeTarget == "start"
        val initialMinute =
            if (isStart) {
                state.workingHours.startMinuteOfDay
            } else {
                state.workingHours.endMinuteOfDay
            }
        WorkingHoursTimePickerDialog(
            title =
                stringResource(
                    if (isStart) {
                        R.string.settings_working_hours_pick_start
                    } else {
                        R.string.settings_working_hours_pick_end
                    },
                ),
            initialMinuteOfDay = initialMinute,
            onDismiss = { editingTimeTarget = null },
            onConfirm = { minuteOfDay ->
                if (isStart) {
                    callbacks.onSelectWorkingHoursStartMinute(minuteOfDay)
                } else {
                    callbacks.onSelectWorkingHoursEndMinute(minuteOfDay)
                }
                editingTimeTarget = null
            },
        )
    }
}

@Composable
internal fun WorkingHoursDayChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val containerColor =
        if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        }
    val contentColor =
        if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            extended.textTertiary
        }
    val borderColor =
        if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        } else {
            extended.cardBorder
        }

    Box(
        modifier =
            modifier
                .litHubMinTouchTarget(minWidth = 0.dp)
                .clip(LitHubControlShape)
                .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() }),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp),
            shape = LitHubControlShape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            ) {
                Text(
                    text = label,
                    style =
                        LitHubMetaTextStyle.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkingHoursTimePickerDialog(
    title: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val clamped = initialMinuteOfDay.coerceIn(0, WorkingHoursConfig.MAX_MINUTE_OF_DAY)
    val pickerState =
        rememberTimePickerState(
            initialHour = clamped / WorkingHoursConfig.MINUTES_PER_HOUR,
            initialMinute = clamped % WorkingHoursConfig.MINUTES_PER_HOUR,
            is24Hour = true,
        )

    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TimePicker(state = pickerState)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val selectedMinute =
                        pickerState.hour * WorkingHoursConfig.MINUTES_PER_HOUR + pickerState.minute
                    onConfirm(selectedMinute)
                },
            ) {
                Text(text = stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun dayOfWeekShortLabel(day: DayOfWeek): String =
    stringResource(
        when (day) {
            DayOfWeek.MONDAY -> R.string.settings_day_mon
            DayOfWeek.TUESDAY -> R.string.settings_day_tue
            DayOfWeek.WEDNESDAY -> R.string.settings_day_wed
            DayOfWeek.THURSDAY -> R.string.settings_day_thu
            DayOfWeek.FRIDAY -> R.string.settings_day_fri
            DayOfWeek.SATURDAY -> R.string.settings_day_sat
            DayOfWeek.SUNDAY -> R.string.settings_day_sun
        },
    )

@Composable
private fun formatActiveDaysSummary(days: Set<DayOfWeek>): String =
    when {
        days == WorkingHoursConfig.DEFAULT_ACTIVE_DAYS -> stringResource(R.string.settings_days_weekdays)
        days.size == WorkingHoursConfig.ORDERED_DAYS.size -> stringResource(R.string.settings_days_every_day)
        else ->
            WorkingHoursConfig.ORDERED_DAYS
                .filter { it in days }
                .map { dayOfWeekShortLabel(it) }
                .joinToString(", ")
    }

private val ALERT_REASON_DESCRIPTION_RES: Map<NotificationReason, Int> =
    mapOf(
        NotificationReason.REVIEW_REQUESTED to R.string.settings_alert_reason_review_requested,
        NotificationReason.MENTION to R.string.settings_alert_reason_mention,
        NotificationReason.TEAM_MENTION to R.string.settings_alert_reason_team_mention,
        NotificationReason.ASSIGN to R.string.settings_alert_reason_assign,
        NotificationReason.APPROVAL_REQUESTED to R.string.settings_alert_reason_approval_requested,
        NotificationReason.SECURITY_ALERT to R.string.settings_alert_reason_security_alert,
        NotificationReason.COMMENT to R.string.settings_alert_reason_comment,
        NotificationReason.AUTHOR to R.string.settings_alert_reason_author,
        NotificationReason.CI_ACTIVITY to R.string.settings_alert_reason_ci_activity,
        NotificationReason.STATE_CHANGE to R.string.settings_alert_reason_state_change,
        NotificationReason.INVITATION to R.string.settings_alert_reason_invitation,
        NotificationReason.SUBSCRIBED to R.string.settings_alert_reason_subscribed,
        NotificationReason.MANUAL to R.string.settings_alert_reason_manual,
        NotificationReason.OTHER to R.string.settings_alert_reason_other,
    )

@Composable
private fun alertReasonDescription(reason: NotificationReason): String =
    stringResource(ALERT_REASON_DESCRIPTION_RES.getValue(reason))

@Composable
fun NetworkSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors
    val snapshot = state.dnsSnapshot
    val fastlyHosts =
        remember(snapshot.hosts) {
            snapshot.hosts.filter { it.group == DnsNodeGroup.FASTLY_CDN }
        }
    val coreHosts =
        remember(snapshot.hosts) {
            snapshot.hosts.filter { it.group == DnsNodeGroup.GITHUB_CORE }
        }
    var diagnosticsExpanded by rememberSaveable { mutableStateOf(false) }

    val refreshTimeLabel =
        if (snapshot.lastRefreshedAtMs > 0L) {
            val lastRefreshedIso =
                remember(snapshot.lastRefreshedAtMs) {
                    Instant.ofEpochMilli(snapshot.lastRefreshedAtMs).toString()
                }
            rememberFormattedRelativeTime(lastRefreshedIso)
        } else {
            stringResource(R.string.settings_dns_never_refreshed)
        }

    val refreshSubtitle =
        when {
            snapshot.isRefreshing -> stringResource(R.string.settings_dns_refreshing_subtitle)
            state.dnsOnlyMode -> stringResource(R.string.settings_dns_only_subtitle, refreshTimeLabel)
            else -> stringResource(R.string.settings_dns_refresh_subtitle, refreshTimeLabel)
        }

    SettingsSubScreenScaffold(
        title = stringResource(SettingsCategory.NETWORK.titleRes),
        onBack = onBack,
    ) {
        item(key = "network-acceleration") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_network_accel))
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.Language,
                    title = stringResource(R.string.settings_doh_title),
                    subtitle = stringResource(R.string.settings_doh_desc),
                    checked = state.dohEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleDoh(checked)
                    },
                )
                SettingsToggleRow(
                    icon = LitHubIcons.Key,
                    title = stringResource(R.string.settings_sni_title),
                    subtitle = stringResource(R.string.settings_sni_desc),
                    checked = state.sniDisguiseEnabled,
                    onCheckedChange = { checked ->
                        if (checked) haptics.toggleOn() else haptics.toggleOff()
                        callbacks.onToggleSniDisguise(checked)
                    },
                )
            }
        }

        item(key = "network-endpoint") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_active_endpoint))
            SettingsGroupCard {
                SettingsInfoRow(
                    icon = LitHubIcons.Business,
                    title = stringResource(R.string.settings_github_host_title),
                    value = state.activeHost.ifBlank { "github.com" },
                    subtitle = stringResource(R.string.settings_github_host_desc),
                )
                SettingsInfoRow(
                    icon = LitHubIcons.DataObject,
                    title = stringResource(R.string.settings_api_endpoint_title),
                    value = state.activeApiBaseUrl.removePrefix("https://").trimEnd('/'),
                )
            }
        }

        item(key = "network-diagnostics-disclosure") {
            Spacer(modifier = Modifier.height(12.dp))
            LitHubZenDisclosureRow(
                label = stringResource(R.string.settings_connection_diagnostics),
                subtitle = stringResource(R.string.settings_connection_diagnostics_desc),
                expanded = diagnosticsExpanded,
                onToggle = {
                    haptics.segmentTick()
                    diagnosticsExpanded = !diagnosticsExpanded
                },
                pillContainer = true,
            )
        }

        if (diagnosticsExpanded) {
            item(key = "network-node-updates") {
                SettingsGroupLabel(title = stringResource(R.string.settings_section_node_updates))
                SettingsGroupCard {
                    SettingsActionRow(
                        icon = LitHubIcons.Sync,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title =
                            stringResource(
                                if (snapshot.isRefreshing) {
                                    R.string.settings_optimizing_nodes
                                } else {
                                    R.string.settings_reresolve_optimize
                                },
                            ),
                        subtitle = refreshSubtitle,
                        enabled = state.dohEnabled && !snapshot.isRefreshing,
                        onClick = {
                            haptics.confirm()
                            callbacks.onRefreshDnsNodes()
                        },
                        trailing =
                            if (snapshot.isRefreshing) {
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
                        title = stringResource(R.string.settings_dns_only_title),
                        subtitle = stringResource(R.string.settings_dns_only_desc),
                        checked = state.dnsOnlyMode,
                        onCheckedChange = { checked ->
                            if (checked) haptics.toggleOn() else haptics.toggleOff()
                            callbacks.onToggleDnsOnlyMode(checked)
                        },
                    )
                    SettingsToggleRow(
                        icon = LitHubIcons.Schedule,
                        title = stringResource(R.string.settings_auto_refresh_nodes_title),
                        subtitle = stringResource(R.string.settings_auto_refresh_nodes_desc),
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
                        val committedIndex =
                            remember(state.dnsAutoRefreshIntervalMinutes) {
                                nearestDnsRefreshIntervalIndex(state.dnsAutoRefreshIntervalMinutes)
                            }
                        SettingsMagneticDurationSliderRow(
                            title = stringResource(R.string.settings_refresh_interval_title),
                            stops = DNS_REFRESH_INTERVAL_STOPS,
                            committedIndex = committedIndex,
                            onCommitIndex = { index ->
                                callbacks.onSelectDnsAutoRefreshInterval(DNS_REFRESH_INTERVAL_STOPS[index].minutes)
                            },
                            accessibilityLabel = stringResource(R.string.settings_node_refresh_interval_cd),
                        )
                    }
                }
            }

            if (fastlyHosts.isNotEmpty()) {
                item(key = "network-fastly-header") {
                    val summary = buildNodeSummary(snapshot.fastlyBestIp, snapshot.fastlyBestRttMs)
                    DnsSectionHeader(
                        title = stringResource(R.string.settings_dns_fastly_nodes),
                        summary = summary,
                    )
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
                    DnsSectionHeader(
                        title = stringResource(R.string.settings_dns_github_core_nodes),
                        summary = summary,
                    )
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
                    DnsSectionHeader(
                        title = stringResource(R.string.settings_dns_resolved_nodes),
                        summary = null,
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = LitHubCardShape,
                        color = LitHubTheme.extendedColors.cardSurface,
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_dns_no_nodes_title),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_dns_no_nodes_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "network-footer-note") {
                Text(
                    text = stringResource(R.string.settings_dns_footer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                )
            }
        }
    }
}

private fun buildNodeSummary(
    ip: String?,
    rttMs: Long?,
): String? {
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
        modifier =
            Modifier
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
                style =
                    LitHubMetaTextStyle
                        .copy(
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
    val ipLine =
        if (hostSnapshot.ips.isEmpty()) {
            stringResource(R.string.settings_dns_no_ip)
        } else {
            hostSnapshot.ips.joinToString(", ")
        }

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick),
        shape = LitHubCardShape,
        color = LitHubTheme.extendedColors.cardSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier =
                Modifier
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
                val badgeText =
                    when {
                        allFailed -> stringResource(R.string.settings_dns_timeout)
                        hostSnapshot.bestRttMs != null -> "${hostSnapshot.bestRttMs}ms"
                        else -> null
                    }
                if (badgeText != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = badgeText,
                        style =
                            LitHubMetaTextStyle
                                .copy(
                                    fontFamily = LitHubMonoFamily,
                                    fontWeight = FontWeight.Medium,
                                ).tabularNumbers(),
                        color =
                            if (allFailed) {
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
                style =
                    MaterialTheme.typography.bodySmall
                        .copy(
                            fontFamily = LitHubMonoFamily,
                            lineHeight = 18.sp,
                        ).tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (hostSnapshot.failedIps.isNotEmpty() && !allFailed) {
                Text(
                    text =
                        stringResource(
                            R.string.settings_dns_deprioritized,
                            hostSnapshot.failedIps.joinToString(", "),
                        ),
                    style =
                        MaterialTheme.typography.labelSmall.copy(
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
        val observer =
            LifecycleEventObserver { _, event ->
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
        title = stringResource(SettingsCategory.PRIVACY.titleRes),
        onBack = onBack,
    ) {
        item(key = "privacy-app-lock") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_app_lock))
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.Key,
                    title = stringResource(R.string.settings_biometric_lock_title),
                    subtitle =
                        if (supportsBiometricLock) {
                            stringResource(R.string.settings_biometric_lock_desc)
                        } else {
                            stringResource(R.string.settings_biometric_unavailable_desc)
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
                    val committedIndex =
                        remember(state.biometricLockTimeoutSeconds) {
                            nearestBiometricTimeoutIndex(state.biometricLockTimeoutSeconds)
                        }
                    SettingsMagneticDurationSliderRow(
                        title = stringResource(R.string.settings_lock_timeout_title),
                        stops = BIOMETRIC_TIMEOUT_STOPS,
                        committedIndex = committedIndex,
                        onCommitIndex = { index ->
                            callbacks.onSelectBiometricTimeout(BIOMETRIC_TIMEOUT_STOPS[index].seconds)
                        },
                        accessibilityLabel = stringResource(R.string.settings_biometric_timeout_cd),
                    )
                }
            }
        }

        item(key = "privacy-screen-protection") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_screen_protection))
            SettingsGroupCard {
                SettingsToggleRow(
                    icon = LitHubIcons.VisibilityOff,
                    title = stringResource(R.string.settings_privacy_screen_title),
                    subtitle = stringResource(R.string.settings_privacy_screen_desc),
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
fun AccountsSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var showSignOutDialog by rememberSaveable { mutableStateOf(false) }

    if (showSignOutDialog) {
        val context = LocalContext.current
        val copy =
            signOutConfirmationContent(
                context = context,
                activeAccountLogin = state.activeAccountLogin,
                totalAccountCount = state.accountCount,
            )
        LitHubDestructiveConfirmDialog(
            title = copy.title,
            message = copy.message,
            confirmLabel = copy.confirmLabel,
            onConfirm = {
                showSignOutDialog = false
                callbacks.onSignOut()
            },
            onDismiss = { showSignOutDialog = false },
        )
    }

    SettingsSubScreenScaffold(
        title = stringResource(SettingsCategory.ACCOUNTS.titleRes),
        onBack = onBack,
    ) {
        item(key = "accounts-manage") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_github_accounts))
            SettingsGroupCard {
                val accountsCountText =
                    if (state.accountCount > 1) {
                        stringResource(R.string.settings_summary_accounts_count, state.accountCount)
                    } else {
                        null
                    }
                val accountSubtitle =
                    buildString {
                        if (!state.activeAccountLogin.isNullOrBlank()) {
                            append("@${state.activeAccountLogin}")
                        }
                        if (accountsCountText != null) {
                            if (isNotEmpty()) append(" · ")
                            append(accountsCountText)
                        }
                    }.ifBlank { stringResource(R.string.settings_manage_signed_in_accounts) }

                SettingsActionRow(
                    icon = LitHubIcons.Person,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = stringResource(R.string.settings_switch_or_add_account),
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
            SettingsGroupLabel(title = stringResource(R.string.settings_section_saved_replies))
            SettingsGroupCard {
                val replySubtitle =
                    if (state.savedRepliesCount == 0) {
                        stringResource(R.string.settings_saved_replies_none)
                    } else {
                        val countLabel =
                            pluralStringResource(
                                R.plurals.saved_replies_count,
                                state.savedRepliesCount,
                                state.savedRepliesCount,
                            )
                        stringResource(R.string.settings_saved_replies_with_count, countLabel)
                    }
                SettingsActionRow(
                    icon = LitHubIcons.ChatBubbleOutline,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = stringResource(R.string.settings_local_saved_replies),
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
            SettingsGroupLabel(title = stringResource(R.string.settings_section_session))
            SettingsGroupCard {
                SettingsActionRow(
                    icon = LitHubIcons.Logout,
                    iconTint = extended.coral,
                    title = stringResource(R.string.settings_sign_out),
                    titleColor = extended.coral,
                    subtitle = state.activeAccountLogin?.let { stringResource(R.string.settings_sign_out_of, it) },
                    onClick = { showSignOutDialog = true },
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
    val haptics = rememberLitHubHaptics()
    var diagnosticsExpanded by rememberSaveable { mutableStateOf(false) }

    SettingsSubScreenScaffold(
        title = stringResource(SettingsCategory.ABOUT.titleRes),
        onBack = onBack,
    ) {
        item(key = "about-app") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_application))
            SettingsGroupCard {
                SettingsInfoRow(
                    icon = LitHubIcons.Settings,
                    title = stringResource(R.string.settings_version),
                    value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                )
                SettingsInfoRow(
                    icon = LitHubIcons.Business,
                    title = stringResource(R.string.settings_active_endpoint),
                    value = state.activeHost.ifBlank { "github.com" },
                )
            }
        }

        item(key = "about-links") {
            SettingsGroupLabel(title = stringResource(R.string.settings_section_links))
            SettingsGroupCard {
                SettingsActionRow(
                    icon = LitHubIcons.OpenInNew,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = stringResource(R.string.settings_github_status),
                    subtitle = GITHUB_STATUS_URL,
                    onClick = { callbacks.onOpenUrl(GITHUB_STATUS_URL) },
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

        item(key = "about-diagnostics-disclosure") {
            Spacer(modifier = Modifier.height(12.dp))
            LitHubZenDisclosureRow(
                label = stringResource(R.string.settings_app_diagnostics),
                expanded = diagnosticsExpanded,
                onToggle = {
                    haptics.segmentTick()
                    diagnosticsExpanded = !diagnosticsExpanded
                },
                pillContainer = true,
            )
            AnimatedVisibility(
                visible = diagnosticsExpanded,
                enter = LitHubMotion.expandEnter(),
                exit = LitHubMotion.collapseExit(),
            ) {
                SettingsGroupCard {
                    SettingsInfoRow(
                        icon = LitHubIcons.BugReport,
                        title = stringResource(R.string.settings_build_type),
                        value = BuildConfig.BUILD_TYPE,
                    )
                    SettingsInfoRow(
                        icon = LitHubIcons.Code,
                        title = stringResource(R.string.settings_android_runtime),
                        value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    )
                }
            }
        }
    }
}

private const val MAX_OFFLINE_RETRIES_DISPLAY = 5

@Composable
private fun OfflineQueueCountBadges(
    pendingCount: Int,
    failedCount: Int,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pendingCount > 0) {
            Surface(
                shape = LitHubControlShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                Text(
                    text = stringResource(R.string.settings_summary_pending_count, pendingCount),
                    style = LitHubMetaTextStyle.tabularNumbers().copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        if (failedCount > 0) {
            Surface(
                shape = LitHubControlShape,
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
            ) {
                Text(
                    text = stringResource(R.string.settings_summary_failed_count, failedCount),
                    style = LitHubMetaTextStyle.tabularNumbers().copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun OfflineQueueRecoverySection(
    actions: List<OfflinePendingAction>,
    failedCount: Int,
    isReplaying: Boolean,
    onRetryFailedAction: (Long) -> Unit,
    onRetryAllFailedActions: () -> Unit,
    onDiscardOfflineAction: (Long) -> Unit,
    onDiscardAllFailedActions: () -> Unit,
) {
    val orderedActions =
        remember(actions) {
            actions.sortedWith(
                compareByDescending<OfflinePendingAction> { it.status == OfflinePendingAction.STATUS_FAILED }
                    .thenBy { it.createdAtMs }
                    .thenBy { it.id },
            )
        }

    SettingsGroupLabel(title = stringResource(R.string.settings_section_offline_queue))
    SettingsGroupCard {
        if (failedCount > 0) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        pluralStringResource(
                            R.plurals.settings_offline_failed_review,
                            failedCount,
                            failedCount,
                        ),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onRetryAllFailedActions,
                        enabled = !isReplaying,
                    ) {
                        Text(text = stringResource(R.string.settings_offline_retry_all))
                    }
                    TextButton(
                        onClick = onDiscardAllFailedActions,
                        enabled = !isReplaying,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_offline_discard_failed),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
        }

        orderedActions.forEachIndexed { index, action ->
            if (index > 0) {
                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
            }
            OfflineQueueActionRow(
                action = action,
                isReplaying = isReplaying,
                onRetry = { onRetryFailedAction(action.id) },
                onDiscard = { onDiscardOfflineAction(action.id) },
            )
        }
    }
}

@Composable
private fun OfflineQueueActionRow(
    action: OfflinePendingAction,
    isReplaying: Boolean,
    onRetry: () -> Unit,
    onDiscard: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isFailed = action.status == OfflinePendingAction.STATUS_FAILED
    val context = LocalContext.current
    val display =
        remember(action.id, action.actionType, action.targetKey, action.payloadJson, context) {
            describeOfflineAction(context, action)
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = display.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = LitHubControlShape,
                color =
                    if (isFailed) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    },
            ) {
                Text(
                    text =
                        stringResource(
                            if (isFailed) {
                                R.string.settings_offline_status_failed
                            } else {
                                R.string.settings_offline_status_pending
                            },
                        ),
                    style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }

        Text(
            text = display.target,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = LitHubMonoFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (!display.preview.isNullOrBlank()) {
            Text(
                text = display.preview,
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text =
                    stringResource(
                        R.string.settings_offline_retries,
                        action.retryCount,
                        MAX_OFFLINE_RETRIES_DISPLAY,
                    ),
                style = LitHubMetaTextStyle.tabularNumbers(),
                color = if (isFailed) MaterialTheme.colorScheme.error else extended.textTertiary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isFailed) {
                    TextButton(
                        onClick = onRetry,
                        enabled = !isReplaying,
                    ) {
                        Text(text = stringResource(R.string.common_retry))
                    }
                }
                TextButton(
                    onClick = onDiscard,
                    enabled = !isReplaying,
                ) {
                    Text(
                        text = stringResource(R.string.settings_offline_discard),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

private data class OfflineActionDisplay(
    val title: String,
    val target: String,
    val preview: String? = null,
)

private fun describeOfflineAction(
    context: android.content.Context,
    action: OfflinePendingAction,
): OfflineActionDisplay {
    val payload =
        action.payloadJson
            .trim()
            .takeIf { it.isNotEmpty() }
            ?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }
    val target = action.targetKey.trim().ifBlank { context.getString(R.string.settings_offline_unknown_target) }
    return when (action.actionType) {
        OfflinePendingAction.ACTION_STAR_REPO -> {
            val starred = payload?.get("starred")?.jsonPrimitive?.booleanOrNull ?: true
            OfflineActionDisplay(
                title =
                    context.getString(
                        if (starred) {
                            R.string.settings_offline_action_star
                        } else {
                            R.string.settings_offline_action_unstar
                        },
                    ),
                target = target,
            )
        }
        OfflinePendingAction.ACTION_MARK_NOTIFICATION_READ ->
            OfflineActionDisplay(
                title = context.getString(R.string.settings_offline_action_mark_read),
                target = context.getString(R.string.settings_offline_target_thread, target),
            )
        OfflinePendingAction.ACTION_ISSUE_COMMENT -> {
            val bodyPreview =
                payload
                    ?.get("body")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.trim()
            OfflineActionDisplay(
                title = context.getString(R.string.settings_offline_action_issue_comment),
                target = target,
                preview = bodyPreview,
            )
        }
        else ->
            OfflineActionDisplay(
                title = action.actionType,
                target = target,
            )
    }
}

private const val GITHUB_STATUS_URL = "https://www.githubstatus.com"
private const val CODE_FONT_SIZE_MIN_SP = 11
private const val CODE_FONT_SIZE_MAX_SP = 18
private const val CODE_FONT_SIZE_SLIDER_STEPS = 6
