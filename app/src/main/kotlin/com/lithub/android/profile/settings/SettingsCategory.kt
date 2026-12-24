package com.lithub.android.profile.settings

import androidx.annotation.StringRes
import com.lithub.android.R
import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.ZenModeConfig
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shared contract for stops rendered by [SettingsMagneticSlider].
 */
interface MagneticSliderStop {
    val label: String
    val shortLabel: String
    val showAxisLabel: Boolean
}

/**
 * Discrete preset stop for the biometric lock timeout magnetic slider.
 */
data class BiometricTimeoutStop(
    val seconds: Int,
    override val label: String,
    override val shortLabel: String,
    override val showAxisLabel: Boolean = false,
) : MagneticSliderStop

/**
 * Discrete preset stop for the background sync interval magnetic slider.
 */
data class SyncIntervalStop(
    val minutes: Int,
    override val label: String,
    override val shortLabel: String,
    override val showAxisLabel: Boolean = false,
) : MagneticSliderStop

val SYNC_INTERVAL_STOPS: List<SyncIntervalStop> = listOf(
    SyncIntervalStop(minutes = 15, label = "15 min", shortLabel = "15m", showAxisLabel = true),
    SyncIntervalStop(minutes = 30, label = "30 min", shortLabel = "30m"),
    SyncIntervalStop(minutes = 45, label = "45 min", shortLabel = "45m"),
    SyncIntervalStop(minutes = 60, label = "1 hr", shortLabel = "1h", showAxisLabel = true),
    SyncIntervalStop(minutes = 120, label = "2 hr", shortLabel = "2h"),
    SyncIntervalStop(minutes = 180, label = "3 hr", shortLabel = "3h", showAxisLabel = true),
    SyncIntervalStop(minutes = 360, label = "6 hr", shortLabel = "6h"),
    SyncIntervalStop(minutes = 720, label = "12 hr", shortLabel = "12h"),
    SyncIntervalStop(minutes = 1440, label = "24 hr", shortLabel = "24h", showAxisLabel = true),
)

fun nearestSyncIntervalIndex(
    minutes: Int,
    stops: List<SyncIntervalStop> = SYNC_INTERVAL_STOPS,
): Int {
    if (stops.isEmpty()) return 0
    val clamped = minutes.coerceAtLeast(15)
    var bestIndex = 0
    var bestDistance = Int.MAX_VALUE
    for (index in stops.indices) {
        val distance = abs(stops[index].minutes - clamped)
        if (distance < bestDistance) {
            bestDistance = distance
            bestIndex = index
        }
    }
    return bestIndex
}

/**
 * Nonlinear lock timeout detents giving fine control for short windows (0s–2m)
 * alongside relaxed intervals up to 1 hour.
 */
val BIOMETRIC_TIMEOUT_STOPS: List<BiometricTimeoutStop> = listOf(
    BiometricTimeoutStop(seconds = 0, label = "Immediate", shortLabel = "Imm.", showAxisLabel = true),
    BiometricTimeoutStop(seconds = 15, label = "15 sec", shortLabel = "15s"),
    BiometricTimeoutStop(seconds = 30, label = "30 sec", shortLabel = "30s"),
    BiometricTimeoutStop(seconds = 60, label = "1 min", shortLabel = "1m", showAxisLabel = true),
    BiometricTimeoutStop(seconds = 120, label = "2 min", shortLabel = "2m"),
    BiometricTimeoutStop(seconds = 300, label = "5 min", shortLabel = "5m", showAxisLabel = true),
    BiometricTimeoutStop(seconds = 600, label = "10 min", shortLabel = "10m"),
    BiometricTimeoutStop(seconds = 900, label = "15 min", shortLabel = "15m", showAxisLabel = true),
    BiometricTimeoutStop(seconds = 1800, label = "30 min", shortLabel = "30m"),
    BiometricTimeoutStop(seconds = 3600, label = "1 hr", shortLabel = "1h", showAxisLabel = true),
)

/**
 * Maps any persisted timeout in seconds to the nearest preset stop index.
 * Ties prefer the shorter (more secure) timeout.
 */
fun nearestBiometricTimeoutIndex(
    seconds: Int,
    stops: List<BiometricTimeoutStop> = BIOMETRIC_TIMEOUT_STOPS,
): Int {
    if (stops.isEmpty()) return 0
    val clamped = seconds.coerceAtLeast(0)
    var bestIndex = 0
    var bestDistance = Int.MAX_VALUE
    for (index in stops.indices) {
        val distance = abs(stops[index].seconds - clamped)
        if (distance < bestDistance) {
            bestDistance = distance
            bestIndex = index
        }
    }
    return bestIndex
}

/**
 * Computes a continuous magnetic-well detent position for a raw slider index.
 * Inside [snapRadius] of a stop, movement is strongly damped so the thumb feels
 * pulled onto the notch; outside, it smoothly eases to the midpoint (0.5) so
 * adjacent intervals join continuously without jumps.
 */
fun magneticDetentPosition(
    rawIndex: Float,
    stopCount: Int,
    snapRadius: Float = 0.22f,
): Float {
    if (stopCount <= 1) return 0f
    val maxIndex = (stopCount - 1).toFloat()
    val clamped = rawIndex.coerceIn(0f, maxIndex)
    val nearest = clamped.roundToInt().coerceIn(0, stopCount - 1)
    val delta = clamped - nearest
    val distance = abs(delta)
    val clampedRadius = snapRadius.coerceIn(0.05f, 0.45f)
    val wellEdgeOutput = clampedRadius * 0.08f
    val warpedDistance = if (distance <= clampedRadius) {
        distance * 0.08f
    } else {
        val t = ((distance - clampedRadius) / (0.5f - clampedRadius)).coerceIn(0f, 1f)
        val eased = t * t
        wellEdgeOutput + (0.5f - wellEdgeOutput) * eased
    }
    return (nearest + if (delta < 0f) -warpedDistance else warpedDistance).coerceIn(0f, maxIndex)
}

/**
 * Top-level hierarchical destinations inside LitHub Settings.
 * `null` represents the Settings Hub overview.
 */
enum class SettingsCategory(
    val title: String,
    val description: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
) {
    ZEN(
        title = "Focus & Zen",
        description = "Calm workspace, minimalist UI, immersive reading & focus filtering",
        titleRes = R.string.settings_cat_focus_zen_title,
        descriptionRes = R.string.settings_cat_focus_zen_desc,
    ),
    APPEARANCE_READING(
        title = "Appearance & Reading",
        description = "Theme, text size, code highlighting, dark-mode diagrams & language",
        titleRes = R.string.settings_cat_appearance_reading_title,
        descriptionRes = R.string.settings_cat_appearance_reading_desc,
    ),
    WIDGETS(
        title = "Home Screen Widgets",
        description = "Live-preview, refresh & add LitHub widgets to your home screen",
        titleRes = R.string.settings_widgets_title,
        descriptionRes = R.string.settings_cat_widgets_desc,
    ),
    ACCOUNTS(
        title = "Accounts & Replies",
        description = "Signed-in GitHub accounts, saved replies & sign out",
        titleRes = R.string.settings_cat_accounts_replies_title,
        descriptionRes = R.string.settings_cat_accounts_replies_desc,
    ),
    PRIVACY(
        title = "Privacy & Security",
        description = "Biometric app lock, lock timeout & screenshot protection",
        titleRes = R.string.settings_cat_privacy_title,
        descriptionRes = R.string.settings_cat_privacy_desc,
    ),
    SYNC_STORAGE(
        title = "Sync & Storage",
        description = "Background refresh schedule, offline queue & local cache",
        titleRes = R.string.settings_cat_sync_storage_title,
        descriptionRes = R.string.settings_cat_sync_storage_desc,
    ),
    NETWORK(
        title = "Connection & Diagnostics",
        description = "Encrypted DNS, connection privacy, GitHub server & diagnostics",
        titleRes = R.string.settings_cat_connection_title,
        descriptionRes = R.string.settings_cat_connection_desc,
    ),
    ABOUT(
        title = "About LitHub",
        description = "App version, GitHub status & diagnostics",
        titleRes = R.string.settings_cat_about_lithub_title,
        descriptionRes = R.string.settings_cat_about_lithub_desc,
    ),
}

/**
 * Primary visual groups displayed on the Settings Hub, ordered by user impact.
 */
enum class SettingsGroup(
    val title: String,
    @param:StringRes val titleRes: Int,
    val categories: List<SettingsCategory>,
) {
    PERSONALIZE(
        title = "Personalize",
        titleRes = R.string.settings_group_personalize,
        categories = listOf(
            SettingsCategory.ZEN,
            SettingsCategory.APPEARANCE_READING,
            SettingsCategory.WIDGETS,
        ),
    ),
    ACCOUNT_AND_APP(
        title = "Account & App",
        titleRes = R.string.settings_group_account_app,
        categories = listOf(
            SettingsCategory.ACCOUNTS,
            SettingsCategory.PRIVACY,
            SettingsCategory.SYNC_STORAGE,
        ),
    ),
}

/**
 * Secondary destinations tucked inside the collapsed "Advanced & About" disclosure on the Settings Hub.
 */
val ADVANCED_SETTINGS_CATEGORIES: List<SettingsCategory> = listOf(
    SettingsCategory.NETWORK,
    SettingsCategory.ABOUT,
)

internal val DNS_REFRESH_INTERVAL_STOPS: List<SyncIntervalStop> = listOf(
    SyncIntervalStop(minutes = 1_440, label = "1 day", shortLabel = "1d", showAxisLabel = true),
    SyncIntervalStop(minutes = 4_320, label = "3 days", shortLabel = "3d", showAxisLabel = true),
    SyncIntervalStop(minutes = 10_080, label = "7 days", shortLabel = "7d", showAxisLabel = true),
    SyncIntervalStop(minutes = 20_160, label = "14 days", shortLabel = "14d", showAxisLabel = true),
    SyncIntervalStop(minutes = 43_200, label = "30 days", shortLabel = "30d", showAxisLabel = true),
)

internal fun nearestDnsRefreshIntervalIndex(minutes: Int): Int {
    if (minutes <= DNS_REFRESH_INTERVAL_STOPS.first().minutes) return 0
    if (minutes >= DNS_REFRESH_INTERVAL_STOPS.last().minutes) return DNS_REFRESH_INTERVAL_STOPS.lastIndex
    return DNS_REFRESH_INTERVAL_STOPS.indices.minByOrNull { index ->
        kotlin.math.abs(DNS_REFRESH_INTERVAL_STOPS[index].minutes - minutes)
    } ?: 2
}

internal fun formatRelativeRefreshTime(lastRefreshedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (lastRefreshedAtMs <= 0L) return "Never refreshed"
    val diffMs = (nowMs - lastRefreshedAtMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    return when {
        minutes < 1L -> "Just now"
        minutes < 60L -> "${minutes}m ago"
        minutes < 24L * 60L -> "${minutes / 60L}h ago"
        else -> "${minutes / (24L * 60L)}d ago"
    }
}

/**
 * Pure formatting helpers for live category summaries and setting labels.
 */
object SettingsFormatters {

    fun formatCacheBytes(bytes: Long): String = when {
        bytes < 1024L -> "${bytes.coerceAtLeast(0L)} B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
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

    fun biometricTimeoutLabel(seconds: Int): String = when {
        seconds <= 0 -> "Immediate"
        seconds < 60 -> "$seconds sec"
        seconds % 3600 == 0 -> "${seconds / 3600} hr"
        seconds % 60 == 0 -> "${seconds / 60} min"
        else -> "${seconds / 60}m ${seconds % 60}s"
    }

    fun syncIntervalLabel(minutes: Int): String = when {
        minutes <= 15 -> "15 min"
        minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60} hr"
        minutes > 60 -> "${minutes / 60}h ${minutes % 60}m"
        else -> "$minutes min"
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

    fun codeFontSizeLabel(codeFontSizeSp: Int): String = when (codeFontSizeSp.coerceIn(11, 18)) {
        in 11..12 -> "Small text"
        in 13..14 -> "Medium text"
        in 15..16 -> "Large text"
        else -> "Extra-large text"
    }

    fun appearanceAndReadingSummary(
        themeMode: ThemeMode,
        codeTheme: CodeTheme,
        codeFontSizeSp: Int,
        pureBlackDarkMode: Boolean = false,
        appLanguageTag: String = "",
    ): String = buildList {
        add(themeModeLabel(themeMode))
        if (pureBlackDarkMode && themeMode != ThemeMode.LIGHT) add("Pure Black")
        add(codeTheme.label)
        add(codeFontSizeLabel(codeFontSizeSp))
        if (appLanguageTag.isNotBlank()) add(languageLabel(appLanguageTag))
    }.joinToString(" · ")

    fun appearanceSummary(
        themeMode: ThemeMode,
        pureBlackDarkMode: Boolean,
        dynamicColor: Boolean,
        appLanguageTag: String,
        hideStatusBar: Boolean = false,
    ): String = buildList {
        add(themeModeLabel(themeMode))
        if (pureBlackDarkMode) add("Pure Black")
        if (dynamicColor) add("Dynamic Color")
        if (hideStatusBar) add("Status bar hidden")
        if (appLanguageTag.isNotBlank()) add(languageLabel(appLanguageTag))
    }.joinToString(" · ")

    fun readingSummary(
        codeTheme: CodeTheme,
        codeFontSizeSp: Int,
        svgAdaptationKey: String,
        codeWordWrapDefault: Boolean,
    ): String = buildList {
        add(codeTheme.label)
        add(codeFontSizeLabel(codeFontSizeSp))
        if (svgAdaptationKey.equals("OFF", ignoreCase = true)) {
            add("Original diagrams")
        } else {
            add("Dark-mode diagrams")
        }
        if (codeWordWrapDefault) add("Word wrap")
    }.joinToString(" · ")

    fun syncAndStorageSummary(
        backgroundSyncEnabled: Boolean,
        backgroundSyncIntervalMinutes: Int,
        pendingActionsCount: Int,
        stats: CacheStorageStats,
    ): String = buildList {
        if (backgroundSyncEnabled) {
            add("Every ${syncIntervalLabel(backgroundSyncIntervalMinutes)}")
        } else {
            add("Manual sync")
        }
        if (pendingActionsCount > 0) {
            add("$pendingActionsCount pending")
        }
        add("${formatCacheBytes(stats.totalDiskBytes)} saved")
    }.joinToString(" · ")

    fun syncSummary(
        backgroundSyncEnabled: Boolean,
        backgroundSyncIntervalMinutes: Int,
        pendingActionsCount: Int,
    ): String = buildList {
        if (backgroundSyncEnabled) {
            add("Every ${syncIntervalLabel(backgroundSyncIntervalMinutes)}")
        } else {
            add("Manual sync")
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
        when {
            dohEnabled && sniDisguiseEnabled -> {
                add("Encrypted DNS")
                add("Connection privacy")
            }
            dohEnabled -> add("Encrypted DNS")
            sniDisguiseEnabled -> add("Connection privacy")
            else -> add("Standard connection")
        }
        add(activeHost.ifBlank { "github.com" })
    }.joinToString(" · ")

    fun privacySummary(
        biometricLockEnabled: Boolean,
        biometricLockTimeoutSeconds: Int,
        privacyScreenEnabled: Boolean,
    ): String = buildList {
        if (biometricLockEnabled) {
            add("Biometric lock (${biometricTimeoutLabel(biometricLockTimeoutSeconds)})")
        } else {
            add("App lock off")
        }
        if (privacyScreenEnabled) add("Screenshots blocked")
    }.joinToString(" · ")

    fun storageSummary(
        stats: CacheStorageStats,
        cachedRepoCount: Int,
    ): String = buildList {
        add("${formatCacheBytes(stats.totalDiskBytes)} saved")
        if (cachedRepoCount > 0) add("$cachedRepoCount repos")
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
