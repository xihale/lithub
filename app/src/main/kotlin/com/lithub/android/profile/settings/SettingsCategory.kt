package com.lithub.android.profile.settings

import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.ZenModeConfig

/**
 * Top-level hierarchical destinations inside LitHub Settings.
 * `null` represents the Settings Hub overview.
 */
enum class SettingsCategory(
    val title: String,
    val description: String,
) {
    ZEN(
        title = "Zen Mode",
        description = "Calm anti-noise, minimalist UI, immersive reading & focus filtering",
    ),
    APPEARANCE(
        title = "Appearance & Display",
        description = "Theme, Pure Black OLED, Dynamic Color, language, motion & haptics",
    ),
    READING(
        title = "Reading & Markdown",
        description = "SVG dark mode, code theme, font size, word wrap & link handling",
    ),
    ACCOUNTS(
        title = "Accounts & Saved Replies",
        description = "Signed-in GitHub accounts, local saved replies & sign out",
    ),
    NETWORK(
        title = "Network & Endpoints",
        description = "GitHub host, DNS over HTTPS (DoH) & SNI optimization",
    ),
    SYNC(
        title = "Sync & Offline",
        description = "Background refresh schedule, manual sync & pending offline queue",
    ),
    PRIVACY(
        title = "Privacy & Security",
        description = "Biometric app lock, lock timeout & screenshot protection",
    ),
    STORAGE(
        title = "Storage & Cache",
        description = "Disk & memory cache breakdown and local data cleanup",
    ),
    ABOUT(
        title = "About & Diagnostics",
        description = "App version, runtime environment & GitHub repository",
    ),
}

/**
 * Logical visual groups displayed on the Settings Hub, ordered by user impact.
 */
enum class SettingsGroup(
    val title: String,
    val categories: List<SettingsCategory>,
) {
    CORE(
        title = "Core & Personalization",
        categories = listOf(
            SettingsCategory.ZEN,
            SettingsCategory.APPEARANCE,
            SettingsCategory.READING,
            SettingsCategory.ACCOUNTS,
        ),
    ),
    CONNECTIVITY(
        title = "Connectivity & Security",
        categories = listOf(
            SettingsCategory.NETWORK,
            SettingsCategory.SYNC,
            SettingsCategory.PRIVACY,
        ),
    ),
    MAINTENANCE(
        title = "Maintenance & Info",
        categories = listOf(
            SettingsCategory.STORAGE,
            SettingsCategory.ABOUT,
        ),
    ),
}

/**
 * Pure formatting helpers for live category summaries and setting labels.
 */
object SettingsFormatters {

    fun formatCacheBytes(bytes: Long): String = when {
        bytes < 1024L -> "${bytes.coerceAtLeast(0L)} B"
        bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
        else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    }

    fun themeModeLabel(mode: ThemeMode): String = when (mode) {
        ThemeMode.SYSTEM -> "System"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }

    fun languageLabel(tag: String): String = when {
        tag.startsWith("zh", ignoreCase = true) -> "中文"
        tag.startsWith("en", ignoreCase = true) -> "English"
        else -> "System"
    }

    fun biometricTimeoutLabel(seconds: Int): String = when (seconds) {
        0 -> "Immediate"
        300 -> "5 min"
        else -> "1 min"
    }

    fun syncIntervalLabel(minutes: Int): String = when {
        minutes <= 15 -> "15 min"
        minutes >= 60 -> "60 min"
        else -> "30 min"
    }

    fun svgAdaptationLabel(modeKey: String): String = when (modeKey.uppercase()) {
        "SMART_INVERT" -> "Smart Invert"
        "OFF" -> "Off"
        else -> "Auto"
    }

    fun contrastLabel(contrastKey: String): String = when (contrastKey.uppercase()) {
        "MEDIUM" -> "Medium"
        "HIGH" -> "High"
        else -> "Standard"
    }

    fun startTabLabel(tabKey: String): String = when (tabKey.uppercase()) {
        "INBOX" -> "Inbox"
        "EXPLORE" -> "Explore"
        "PROFILE" -> "Profile"
        else -> "Today"
    }

    fun zenModeSummary(config: ZenModeConfig): String = when {
        !config.enabled -> "Off"
        config.activePillarCount == 4 -> "On · All 4 pillars active"
        config.activePillarCount == 0 -> "On · No pillars enabled"
        else -> "On · ${config.activePillarCount} of 4 pillars"
    }

    fun appearanceSummary(
        themeMode: ThemeMode,
        pureBlackDarkMode: Boolean,
        dynamicColor: Boolean,
        appLanguageTag: String,
    ): String = buildList {
        add(themeModeLabel(themeMode))
        if (pureBlackDarkMode) add("Pure Black")
        if (dynamicColor) add("Dynamic Color")
        if (appLanguageTag.isNotBlank()) add(languageLabel(appLanguageTag))
    }.joinToString(" · ")

    fun readingSummary(
        codeTheme: CodeTheme,
        codeFontSizeSp: Int,
        svgAdaptationKey: String,
        codeWordWrapDefault: Boolean,
    ): String = buildList {
        add(codeTheme.label)
        add("${codeFontSizeSp.coerceIn(11, 18)}sp")
        add("SVG ${svgAdaptationLabel(svgAdaptationKey)}")
        if (codeWordWrapDefault) add("Wrap on")
    }.joinToString(" · ")

    fun syncSummary(
        backgroundSyncEnabled: Boolean,
        backgroundSyncIntervalMinutes: Int,
        pendingActionsCount: Int,
    ): String = buildList {
        if (backgroundSyncEnabled) {
            add("Every ${syncIntervalLabel(backgroundSyncIntervalMinutes)}")
        } else {
            add("Background off")
        }
        if (pendingActionsCount > 0) {
            add("$pendingActionsCount pending")
        }
    }.joinToString(" · ")

    fun networkSummary(
        dohEnabled: Boolean,
        sniDisguiseEnabled: Boolean,
        activeHost: String,
    ): String = buildList {
        add(if (dohEnabled) "DoH on" else "DoH off")
        add(if (sniDisguiseEnabled) "SNI on" else "SNI off")
        add(activeHost.ifBlank { "github.com" })
    }.joinToString(" · ")

    fun privacySummary(
        biometricLockEnabled: Boolean,
        biometricLockTimeoutSeconds: Int,
        privacyScreenEnabled: Boolean,
    ): String = buildList {
        if (biometricLockEnabled) {
            add("Biometric (${biometricTimeoutLabel(biometricLockTimeoutSeconds)})")
        } else {
            add("Biometric off")
        }
        if (privacyScreenEnabled) add("Privacy screen on")
    }.joinToString(" · ")

    fun storageSummary(
        stats: CacheStorageStats,
        cachedRepoCount: Int,
    ): String = buildList {
        add(formatCacheBytes(stats.totalDiskBytes))
        if (cachedRepoCount > 0) add("$cachedRepoCount repos")
        if (stats.memoryEntryCount > 0) add("${stats.memoryEntryCount} in memory")
    }.joinToString(" · ")

    fun accountsSummary(
        activeAccountLogin: String?,
        accountCount: Int,
        savedRepliesCount: Int,
    ): String = buildList {
        if (!activeAccountLogin.isNullOrBlank()) {
            add("@$activeAccountLogin")
        }
        if (accountCount > 1) {
            add("$accountCount accounts")
        }
        if (savedRepliesCount > 0) {
            add("$savedRepliesCount saved ${if (savedRepliesCount == 1) "reply" else "replies"}")
        }
    }.joinToString(" · ").ifBlank { "Manage accounts & saved replies" }
}
