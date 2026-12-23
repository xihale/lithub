package com.lithub.android.profile.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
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

/**
 * Top-level hierarchical Settings Hub showing an account summary banner
 * and logically grouped category cards with live current-value summaries.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubScreen(
    state: SettingsDisplayState,
    onBack: () -> Unit,
    onOpenCategory: (SettingsCategory) -> Unit,
    onOpenAccountSwitcher: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()
    val context = LocalContext.current
    var activeWidgetCount by remember { mutableStateOf(queryTotalActiveWidgets(context)) }
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        activeWidgetCount = queryTotalActiveWidgets(context)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LitHubTopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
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
                    SettingsGroupLabel(title = group.title)
                    SettingsGroupCard {
                        group.categories.forEachIndexed { index, category ->
                            if (index > 0) {
                                LitHubHairlineDivider(startIndent = 68.dp, endIndent = 16.dp)
                            }
                            val visual = categoryVisuals(category)
                            val rowTitle = if (category == SettingsCategory.WIDGETS) {
                                stringResource(R.string.settings_widgets_title)
                            } else {
                                category.title
                            }
                            val rowSummary = if (category == SettingsCategory.WIDGETS) {
                                if (activeWidgetCount > 0) {
                                    stringResource(R.string.settings_widgets_hub_summary_active, activeWidgetCount)
                                } else {
                                    stringResource(R.string.settings_widgets_hub_summary_none)
                                }
                            } else {
                                categorySummary(category, state)
                            }
                            val rowBadge = if (category == SettingsCategory.WIDGETS) {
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
                    label = "Advanced & About",
                    subtitle = "Connection acceleration, diagnostics, and app version",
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
                                title = category.title,
                                summary = categorySummary(category, state),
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LitHubAvatar(
                avatarUrl = avatarUrl,
                fallbackName = displayName?.takeIf { it.isNotBlank() } ?: login ?: "Account",
                size = 44.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = displayName?.takeIf { it.isNotBlank() }
                        ?: login?.let { "@$it" }
                        ?: "GitHub Account",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildString {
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
                contentDescription = "Switch account",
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
        SettingsCategory.ZEN -> CategoryVisual(
            icon = LitHubIcons.Zen,
            containerColor = scheme.primaryContainer,
            iconTint = scheme.primary,
        )
        SettingsCategory.APPEARANCE_READING -> CategoryVisual(
            icon = LitHubIcons.WbSunny,
            containerColor = scheme.primary.copy(alpha = 0.14f),
            iconTint = scheme.primary,
        )
        SettingsCategory.WIDGETS -> CategoryVisual(
            icon = WidgetsGridIcon,
            containerColor = extended.amberContainer,
            iconTint = extended.amber,
        )
        SettingsCategory.ACCOUNTS -> CategoryVisual(
            icon = LitHubIcons.Person,
            containerColor = scheme.secondaryContainer,
            iconTint = scheme.onSecondaryContainer,
        )
        SettingsCategory.PRIVACY -> CategoryVisual(
            icon = LitHubIcons.Key,
            containerColor = extended.coralContainer,
            iconTint = extended.coral,
        )
        SettingsCategory.SYNC_STORAGE -> CategoryVisual(
            icon = LitHubIcons.Sync,
            containerColor = scheme.primaryContainer,
            iconTint = scheme.primary,
        )
        SettingsCategory.NETWORK -> CategoryVisual(
            icon = LitHubIcons.Language,
            containerColor = extended.amberContainer,
            iconTint = extended.amber,
        )
        SettingsCategory.ABOUT -> CategoryVisual(
            icon = LitHubIcons.Settings,
            containerColor = scheme.surfaceContainerHighest,
            iconTint = scheme.onSurfaceVariant,
        )
    }
}

private fun categorySummary(
    category: SettingsCategory,
    state: SettingsDisplayState,
): String = when (category) {
    SettingsCategory.ZEN -> SettingsFormatters.zenModeSummary(state.zenMode)
    SettingsCategory.APPEARANCE_READING -> SettingsFormatters.appearanceAndReadingSummary(
        themeMode = state.themeMode,
        codeTheme = state.codeTheme,
        codeFontSizeSp = state.codeFontSizeSp,
        pureBlackDarkMode = state.pureBlackDarkMode,
        appLanguageTag = state.appLanguageTag,
    )
    SettingsCategory.WIDGETS -> "5 widgets available"
    SettingsCategory.ACCOUNTS -> SettingsFormatters.accountsSummary(
        activeAccountLogin = state.activeAccountLogin,
        accountCount = state.accountCount,
        savedRepliesCount = state.savedRepliesCount,
    )
    SettingsCategory.PRIVACY -> SettingsFormatters.privacySummary(
        biometricLockEnabled = state.biometricLockEnabled,
        biometricLockTimeoutSeconds = state.biometricLockTimeoutSeconds,
        privacyScreenEnabled = state.privacyScreenEnabled,
    )
    SettingsCategory.SYNC_STORAGE -> SettingsFormatters.syncAndStorageSummary(
        backgroundSyncEnabled = state.backgroundSyncEnabled,
        backgroundSyncIntervalMinutes = state.backgroundSyncIntervalMinutes,
        pendingActionsCount = state.pendingActionsCount,
        stats = state.cacheStorageStats,
    )
    SettingsCategory.NETWORK -> SettingsFormatters.networkSummary(
        dohEnabled = state.dohEnabled,
        sniDisguiseEnabled = state.sniDisguiseEnabled,
        activeHost = state.activeHost,
    )
    SettingsCategory.ABOUT -> "Version ${BuildConfig.VERSION_NAME}"
}

private fun categoryBadge(
    category: SettingsCategory,
    state: SettingsDisplayState,
): String? = when (category) {
    SettingsCategory.ZEN -> if (state.zenMode.enabled) "On" else null
    SettingsCategory.SYNC_STORAGE -> if (state.pendingActionsCount > 0) "${state.pendingActionsCount}" else null
    SettingsCategory.ACCOUNTS -> if (state.accountCount > 1) "${state.accountCount}" else null
    else -> null
}
