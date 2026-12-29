package com.lithub.android.profile.settings

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lithub.android.BuildConfig
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.WorkingHoursConfig
import com.lithub.android.onboarding.OnboardingPermissionHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Top-level hierarchical Settings Hub showing an account summary banner
 * and logically grouped category cards with live current-value summaries.
 */
@Composable
fun SettingsHubScreen(
    state: SettingsDisplayState,
    onBack: () -> Unit,
    onOpenCategory: (SettingsCategory) -> Unit,
    onOpenAccountSwitcher: () -> Unit,
    modifier: Modifier = Modifier,
    areNotificationsEnabled: (Context) -> Boolean = OnboardingPermissionHelper::areNotificationsEffectivelyEnabled,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val currentAreNotificationsEnabled by rememberUpdatedState(areNotificationsEnabled)
    var activeWidgetCount by remember { mutableIntStateOf(0) }
    var notificationsGranted by remember(context) {
        mutableStateOf(currentAreNotificationsEnabled(context))
    }
    val skipInitialNotificationRefresh =
        remember(context, lifecycleOwner) {
            booleanArrayOf(true)
        }
    val widgetCountRefreshJob = remember { mutableStateOf<Job?>(null) }
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME, lifecycleOwner = lifecycleOwner) {
        if (skipInitialNotificationRefresh[0]) {
            skipInitialNotificationRefresh[0] = false
        } else {
            notificationsGranted = currentAreNotificationsEnabled(context)
        }
        widgetCountRefreshJob.value?.cancel()
        widgetCountRefreshJob.value =
            scope.launch {
                activeWidgetCount = queryTotalActiveWidgets(context)
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            // Parent shell container already applies topSafeInsets.
            @Suppress("LitHubDesignSystemGuardrail")
            LitHubTopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
        ) {
            item(key = "settings-account-banner") {
                SettingsAccountBanner(
                    login = state.activeAccountLogin,
                    displayName = state.activeAccountDisplayName,
                    avatarUrl = state.activeAccountAvatarUrl,
                    host = state.activeHost,
                    accountCount = state.accountCount,
                    onClick = {
                        haptics.segmentTick()
                        onOpenAccountSwitcher()
                    },
                )
                LitHubHairlineDivider()
            }

            SettingsGroup.entries.forEach { group ->
                item(key = "settings-group-${group.name}") {
                    SettingsGroupLabel(title = stringResource(group.titleRes))
                    SettingsGroupCard {
                        group.categories.forEachIndexed { index, category ->
                            if (index > 0) {
                                LitHubHairlineDivider(startIndent = 68.dp, endIndent = 16.dp)
                            }
                            val visual = categoryVisuals(category)
                            val rowTitle = stringResource(category.titleRes)
                            val rowSummary =
                                if (category == SettingsCategory.NOTIFICATIONS) {
                                    notificationsCategorySummary(
                                        state = state,
                                        notificationsGranted = notificationsGranted,
                                    )
                                } else {
                                    categorySummary(
                                        category = category,
                                        state = state,
                                        activeWidgetCount = activeWidgetCount,
                                    )
                                }
                            val rowBadge =
                                if (category == SettingsCategory.WIDGETS) {
                                    activeWidgetCount.takeIf { it > 0 }?.toString()
                                } else {
                                    categoryBadge(category, state)
                                }
                            SettingsCategoryRow(
                                icon = visual.icon,
                                iconContainerColor = visual.containerColor,
                                iconTint = visual.iconTint,
                                title = rowTitle,
                                summary = rowSummary,
                                badgeText = rowBadge,
                                onClick = {
                                    haptics.segmentTick()
                                    onOpenCategory(category)
                                },
                            )
                        }
                    }
                }
            }

            item(key = "settings-advanced-disclosure") {
                Spacer(modifier = Modifier.height(20.dp))
                LitHubZenDisclosureRow(
                    label = stringResource(R.string.settings_advanced_about_label),
                    subtitle = stringResource(R.string.settings_advanced_about_subtitle),
                    expanded = advancedExpanded,
                    onToggle = {
                        haptics.segmentTick()
                        advancedExpanded = !advancedExpanded
                    },
                    pillContainer = true,
                )
                AnimatedVisibility(
                    visible = advancedExpanded,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    SettingsGroupCard {
                        ADVANCED_SETTINGS_CATEGORIES.forEachIndexed { index, category ->
                            if (index > 0) {
                                LitHubHairlineDivider(startIndent = 68.dp, endIndent = 16.dp)
                            }
                            val visual = categoryVisuals(category)
                            SettingsCategoryRow(
                                icon = visual.icon,
                                iconContainerColor = visual.containerColor,
                                iconTint = visual.iconTint,
                                title = stringResource(category.titleRes),
                                summary = categorySummary(category, state, activeWidgetCount),
                                badgeText = categoryBadge(category, state),
                                onClick = {
                                    haptics.segmentTick()
                                    onOpenCategory(category)
                                },
                            )
                        }
                    }
                }
            }

            item(key = "settings-footer-spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SettingsAccountBanner(
    login: String?,
    displayName: String?,
    avatarUrl: String?,
    host: String,
    accountCount: Int,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    LitHubGroupedCard(
        modifier = Modifier.padding(vertical = 4.dp),
        onClick = onClick,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LitHubAvatar(
                avatarUrl = avatarUrl,
                fallbackName =
                    displayName?.takeIf { it.isNotBlank() } ?: login
                        ?: stringResource(R.string.settings_account_fallback),
                size = 44.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text =
                        displayName?.takeIf { it.isNotBlank() }
                            ?: login?.let { "@$it" }
                            ?: stringResource(R.string.settings_account_github_fallback),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle =
                    buildString {
                        if (!login.isNullOrBlank()) {
                            append("@$login")
                            append(" · ")
                        }
                        append(host.ifBlank { "github.com" })
                    }
                Text(
                    text = subtitle,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (accountCount > 1) {
                Surface(
                    shape = RoundedCornerShape(0.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "$accountCount",
                        style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = stringResource(R.string.settings_switch_account_cd),
                tint = extended.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private data class CategoryVisual(
    val icon: ImageVector,
    val containerColor: Color,
    val iconTint: Color,
)

@Composable
private fun categoryVisuals(category: SettingsCategory): CategoryVisual {
    val scheme = MaterialTheme.colorScheme
    val extended = LitHubTheme.extendedColors
    return when (category) {
        SettingsCategory.ZEN -> CategoryVisual(LitHubIcons.Zen, scheme.primaryContainer, scheme.primary)
        SettingsCategory.APPEARANCE_READING ->
            CategoryVisual(LitHubIcons.WbSunny, scheme.primary.copy(alpha = 0.14f), scheme.primary)
        SettingsCategory.WIDGETS -> CategoryVisual(WidgetsGridIcon, extended.amberContainer, extended.amber)
        SettingsCategory.ACCOUNTS ->
            CategoryVisual(LitHubIcons.Person, scheme.secondaryContainer, scheme.onSecondaryContainer)
        SettingsCategory.PRIVACY -> CategoryVisual(LitHubIcons.Key, extended.coralContainer, extended.coral)
        SettingsCategory.NOTIFICATIONS ->
            CategoryVisual(LitHubIcons.NotificationsNone, extended.amberContainer, extended.amber)
        SettingsCategory.SYNC_STORAGE -> CategoryVisual(LitHubIcons.Sync, scheme.primaryContainer, scheme.primary)
        SettingsCategory.NETWORK -> CategoryVisual(LitHubIcons.Language, extended.amberContainer, extended.amber)
        SettingsCategory.ABOUT ->
            CategoryVisual(LitHubIcons.Settings, scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
    }
}

@Composable
private fun categorySummary(
    category: SettingsCategory,
    state: SettingsDisplayState,
    activeWidgetCount: Int,
): String =
    when (category) {
        SettingsCategory.ZEN ->
            when {
                !state.zenMode.enabled -> stringResource(R.string.common_off)
                state.zenMode.activePillarCount == 4 -> stringResource(R.string.settings_zen_summary_all)
                state.zenMode.activePillarCount == 0 -> stringResource(R.string.settings_zen_summary_none)
                else -> stringResource(R.string.settings_zen_summary_count, state.zenMode.activePillarCount)
            }
        SettingsCategory.APPEARANCE_READING ->
            buildList {
                add(
                    when (state.themeMode) {
                        com.lithub.android.core.model.ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                        com.lithub.android.core.model.ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                        com.lithub.android.core.model.ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                    },
                )
                if (state.pureBlackDarkMode && state.themeMode != com.lithub.android.core.model.ThemeMode.LIGHT) {
                    add(stringResource(R.string.settings_summary_pure_black))
                }
                add(state.codeTheme.label)
                add(SettingsFormatters.codeFontSizeLabel(state.codeFontSizeSp))
                if (state.appLanguageTag.isNotBlank()) {
                    add(SettingsFormatters.languageLabel(state.appLanguageTag))
                }
            }.joinToString(" · ")
        SettingsCategory.WIDGETS ->
            if (activeWidgetCount > 0) {
                stringResource(R.string.settings_widgets_hub_summary_active, activeWidgetCount)
            } else {
                stringResource(R.string.settings_widgets_hub_summary_none)
            }
        SettingsCategory.NOTIFICATIONS ->
            notificationsCategorySummary(state = state, notificationsGranted = true)
        SettingsCategory.SYNC_STORAGE ->
            buildList {
                if (state.backgroundSyncEnabled) {
                    add(
                        stringResource(
                            R.string.settings_summary_sync_every,
                            SettingsFormatters
                                .syncIntervalLabel(state.backgroundSyncIntervalMinutes),
                        ),
                    )
                } else {
                    add(stringResource(R.string.settings_summary_background_off))
                }
                if (state.pendingActionsCount > 0) {
                    add(stringResource(R.string.settings_summary_pending_count, state.pendingActionsCount))
                }
                if (state.failedActionsCount > 0) {
                    add(stringResource(R.string.settings_summary_failed_count, state.failedActionsCount))
                }
                add(SettingsFormatters.formatCacheBytes(state.cacheStorageStats.totalDiskBytes))
                if (state.cachedRepoCount > 0) {
                    add(stringResource(R.string.settings_summary_cached_repos, state.cachedRepoCount))
                }
                if (state.cacheStorageStats.memoryEntryCount > 0) {
                    add(stringResource(R.string.settings_summary_in_memory, state.cacheStorageStats.memoryEntryCount))
                }
            }.joinToString(" · ")
        SettingsCategory.NETWORK ->
            buildList {
                add(
                    stringResource(
                        if (state.dohEnabled) {
                            R.string.settings_summary_doh_on
                        } else {
                            R.string.settings_summary_doh_off
                        },
                    ),
                )
                add(
                    stringResource(
                        if (state.sniDisguiseEnabled) {
                            R.string.settings_summary_sni_on
                        } else {
                            R.string.settings_summary_sni_off
                        },
                    ),
                )
                add(state.activeHost.ifBlank { "github.com" })
            }.joinToString(" · ")
        SettingsCategory.PRIVACY ->
            buildList {
                if (state.biometricLockEnabled) {
                    add(
                        stringResource(
                            R.string.settings_summary_biometric_on,
                            SettingsFormatters
                                .biometricTimeoutLabel(state.biometricLockTimeoutSeconds),
                        ),
                    )
                } else {
                    add(stringResource(R.string.settings_summary_biometric_off))
                }
                if (state.privacyScreenEnabled) add(stringResource(R.string.settings_summary_privacy_screen_on))
            }.joinToString(" · ")
        SettingsCategory.ACCOUNTS ->
            buildList {
                if (!state.activeAccountLogin.isNullOrBlank()) {
                    add("@${state.activeAccountLogin}")
                }
                if (state.accountCount > 1) {
                    add(stringResource(R.string.settings_summary_accounts_count, state.accountCount))
                }
                if (state.savedRepliesCount == 1) {
                    add(stringResource(R.string.settings_summary_saved_replies_one))
                } else if (state.savedRepliesCount > 1) {
                    add(stringResource(R.string.settings_summary_saved_replies_other, state.savedRepliesCount))
                }
            }.joinToString(" · ").ifBlank { stringResource(R.string.settings_summary_accounts_fallback) }
        SettingsCategory.ABOUT -> stringResource(R.string.settings_version_formatted, BuildConfig.VERSION_NAME)
    }

@Composable
private fun categoryBadge(
    category: SettingsCategory,
    state: SettingsDisplayState,
): String? =
    when (category) {
        SettingsCategory.ZEN -> if (state.zenMode.enabled) stringResource(R.string.common_on) else null
        SettingsCategory.SYNC_STORAGE -> {
            val total = state.pendingActionsCount + state.failedActionsCount
            if (total > 0) "$total" else null
        }
        SettingsCategory.ACCOUNTS -> if (state.accountCount > 1) "${state.accountCount}" else null
        else -> null
    }

@Composable
internal fun notificationsCategorySummary(
    state: SettingsDisplayState,
    notificationsGranted: Boolean,
): String {
    if (!notificationsGranted || !state.backgroundSyncEnabled) {
        val parts =
            buildList {
                if (!notificationsGranted) {
                    add(stringResource(R.string.settings_summary_notifications_permission_off))
                }
                if (!state.backgroundSyncEnabled) {
                    add(stringResource(R.string.settings_summary_background_off))
                }
            }
        return parts.joinToString(" · ")
    }
    val activeReasonCount =
        WorkingHoursConfig.CONFIGURABLE_ALERT_REASONS.count { it in state.alertReasons }
    val parts =
        buildList {
            if (activeReasonCount > 0) {
                add(
                    pluralStringResource(
                        R.plurals.settings_summary_notifications_active_alerts,
                        activeReasonCount,
                        activeReasonCount,
                    ),
                )
            } else {
                add(stringResource(R.string.settings_summary_notifications_muted))
            }
            if (state.workingHours.enabled) {
                if (state.workingHours.activeDays.isEmpty()) {
                    add(stringResource(R.string.settings_summary_working_hours_paused))
                } else {
                    val startText = WorkingHoursConfig.formatMinuteOfDay(state.workingHours.startMinuteOfDay)
                    val endText = WorkingHoursConfig.formatMinuteOfDay(state.workingHours.endMinuteOfDay)
                    add(stringResource(R.string.settings_summary_working_hours_on, startText, endText))
                }
            }
        }
    return parts.joinToString(" · ")
}
