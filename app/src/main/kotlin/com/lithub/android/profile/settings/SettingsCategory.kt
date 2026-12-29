package com.lithub.android.profile.settings

import androidx.annotation.StringRes
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.UiText
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shared contract for stops rendered by [SettingsMagneticSlider].
 */
interface MagneticSliderStop {
    val label: UiText
    val shortLabel: UiText
    val showAxisLabel: Boolean
}

/**
 * Discrete preset stop for the biometric lock timeout magnetic slider.
 */
data class BiometricTimeoutStop(
    val seconds: Int,
    override val label: UiText,
    override val shortLabel: UiText,
    override val showAxisLabel: Boolean = false,
) : MagneticSliderStop

/**
 * Discrete preset stop for the background sync interval magnetic slider.
 */
data class SyncIntervalStop(
    val minutes: Int,
    override val label: UiText,
    override val shortLabel: UiText,
    override val showAxisLabel: Boolean = false,
) : MagneticSliderStop

val SYNC_INTERVAL_STOPS: List<SyncIntervalStop> =
    listOf(
        SyncIntervalStop(
            minutes = 15,
            label = UiText.StringResource(R.string.settings_duration_minutes, 15),
            shortLabel = UiText.StringResource(R.string.settings_duration_minutes_short, 15),
            showAxisLabel = true,
        ),
        SyncIntervalStop(
            minutes = 30,
            label = UiText.StringResource(R.string.settings_duration_minutes, 30),
            shortLabel = UiText.StringResource(R.string.settings_duration_minutes_short, 30),
        ),
        SyncIntervalStop(
            minutes = 45,
            label = UiText.StringResource(R.string.settings_duration_minutes, 45),
            shortLabel = UiText.StringResource(R.string.settings_duration_minutes_short, 45),
        ),
        SyncIntervalStop(
            minutes = 60,
            label = UiText.StringResource(R.string.settings_duration_hours, 1),
            shortLabel = UiText.StringResource(R.string.settings_duration_hours_short, 1),
            showAxisLabel = true,
        ),
        SyncIntervalStop(
            minutes = 120,
            label = UiText.StringResource(R.string.settings_duration_hours, 2),
            shortLabel = UiText.StringResource(R.string.settings_duration_hours_short, 2),
        ),
        SyncIntervalStop(
            minutes = 180,
            label = UiText.StringResource(R.string.settings_duration_hours, 3),
            shortLabel = UiText.StringResource(R.string.settings_duration_hours_short, 3),
            showAxisLabel = true,
        ),
        SyncIntervalStop(
            minutes = 360,
            label = UiText.StringResource(R.string.settings_duration_hours, 6),
            shortLabel = UiText.StringResource(R.string.settings_duration_hours_short, 6),
        ),
        SyncIntervalStop(
            minutes = 720,
            label = UiText.StringResource(R.string.settings_duration_hours, 12),
            shortLabel = UiText.StringResource(R.string.settings_duration_hours_short, 12),
        ),
        SyncIntervalStop(
            minutes = 1440,
            label = UiText.StringResource(R.string.settings_duration_hours, 24),
            shortLabel = UiText.StringResource(R.string.settings_duration_hours_short, 24),
            showAxisLabel = true,
        ),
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
val BIOMETRIC_TIMEOUT_STOPS: List<BiometricTimeoutStop> =
    listOf(
        BiometricTimeoutStop(
            seconds = 0,
            label = UiText.StringResource(R.string.settings_duration_immediate),
            shortLabel = UiText.StringResource(R.string.settings_duration_immediate_short),
            showAxisLabel = true,
        ),
        BiometricTimeoutStop(
            seconds = 15,
            label = UiText.StringResource(R.string.settings_duration_seconds, 15),
            shortLabel = UiText.StringResource(R.string.settings_duration_seconds_short, 15),
        ),
        BiometricTimeoutStop(
            seconds = 30,
            label = UiText.StringResource(R.string.settings_duration_seconds, 30),
            shortLabel = UiText.StringResource(R.string.settings_duration_seconds_short, 30),
        ),
        BiometricTimeoutStop(
            seconds = 60,
            label = UiText.StringResource(R.string.settings_duration_minutes, 1),
            shortLabel = UiText.StringResource(R.string.settings_duration_minutes_short, 1),
            showAxisLabel = true,
        ),
        BiometricTimeoutStop(
            seconds = 120,
            label = UiText.StringResource(R.string.settings_duration_minutes, 2),
            shortLabel = UiText.StringResource(R.string.settings_duration_minutes_short, 2),
        ),
        BiometricTimeoutStop(
            seconds = 300,
            label = UiText.StringResource(R.string.settings_duration_minutes, 5),
            shortLabel = UiText.StringResource(R.string.settings_duration_minutes_short, 5),
            showAxisLabel = true,
        ),
        BiometricTimeoutStop(
            seconds = 600,
            label = UiText.StringResource(R.string.settings_duration_minutes, 10),
            shortLabel = UiText.StringResource(R.string.settings_duration_minutes_short, 10),
        ),
        BiometricTimeoutStop(
            seconds = 900,
            label = UiText.StringResource(R.string.settings_duration_minutes, 15),
            shortLabel = UiText.StringResource(R.string.settings_duration_minutes_short, 15),
            showAxisLabel = true,
        ),
        BiometricTimeoutStop(
            seconds = 1800,
            label = UiText.StringResource(R.string.settings_duration_minutes, 30),
            shortLabel = UiText.StringResource(R.string.settings_duration_minutes_short, 30),
        ),
        BiometricTimeoutStop(
            seconds = 3600,
            label = UiText.StringResource(R.string.settings_duration_hours, 1),
            shortLabel = UiText.StringResource(R.string.settings_duration_hours_short, 1),
            showAxisLabel = true,
        ),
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
    val warpedDistance =
        if (distance <= clampedRadius) {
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
    NOTIFICATIONS(
        title = "Notifications",
        description = "Push permission, working hours & alert reasons",
        titleRes = R.string.settings_cat_notifications_title,
        descriptionRes = R.string.settings_cat_notifications_desc,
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
        categories =
            listOf(
                SettingsCategory.ZEN,
                SettingsCategory.APPEARANCE_READING,
                SettingsCategory.WIDGETS,
            ),
    ),
    ACCOUNT_AND_APP(
        title = "Account & App",
        titleRes = R.string.settings_group_account_app,
        categories =
            listOf(
                SettingsCategory.ACCOUNTS,
                SettingsCategory.PRIVACY,
                SettingsCategory.NOTIFICATIONS,
                SettingsCategory.SYNC_STORAGE,
            ),
    ),
}

/**
 * Secondary destinations tucked inside the collapsed "Advanced & About" disclosure on the Settings Hub.
 */
val ADVANCED_SETTINGS_CATEGORIES: List<SettingsCategory> =
    listOf(
        SettingsCategory.NETWORK,
        SettingsCategory.ABOUT,
    )

internal val DNS_REFRESH_INTERVAL_STOPS: List<SyncIntervalStop> =
    listOf(
        SyncIntervalStop(
            minutes = 1_440,
            label = UiText.PluralResource(R.plurals.settings_duration_days, 1, 1),
            shortLabel = UiText.StringResource(R.string.settings_duration_days_short, 1),
            showAxisLabel = true,
        ),
        SyncIntervalStop(
            minutes = 4_320,
            label = UiText.PluralResource(R.plurals.settings_duration_days, 3, 3),
            shortLabel = UiText.StringResource(R.string.settings_duration_days_short, 3),
            showAxisLabel = true,
        ),
        SyncIntervalStop(
            minutes = 10_080,
            label = UiText.PluralResource(R.plurals.settings_duration_days, 7, 7),
            shortLabel = UiText.StringResource(R.string.settings_duration_days_short, 7),
            showAxisLabel = true,
        ),
        SyncIntervalStop(
            minutes = 20_160,
            label = UiText.PluralResource(R.plurals.settings_duration_days, 14, 14),
            shortLabel = UiText.StringResource(R.string.settings_duration_days_short, 14),
            showAxisLabel = true,
        ),
        SyncIntervalStop(
            minutes = 43_200,
            label = UiText.PluralResource(R.plurals.settings_duration_days, 30, 30),
            shortLabel = UiText.StringResource(R.string.settings_duration_days_short, 30),
            showAxisLabel = true,
        ),
    )

internal fun nearestDnsRefreshIntervalIndex(minutes: Int): Int {
    if (minutes <= DNS_REFRESH_INTERVAL_STOPS.first().minutes) return 0
    if (minutes >= DNS_REFRESH_INTERVAL_STOPS.last().minutes) return DNS_REFRESH_INTERVAL_STOPS.lastIndex
    return DNS_REFRESH_INTERVAL_STOPS.indices.minByOrNull { index ->
        kotlin.math.abs(DNS_REFRESH_INTERVAL_STOPS[index].minutes - minutes)
    } ?: 2
}

/**
 * Pure formatting helpers for live category summaries and setting labels.
 */
object SettingsFormatters {
    fun formatCacheBytes(bytes: Long): String =
        when {
            bytes < 1024L -> "${bytes.coerceAtLeast(0L)} B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }

    fun languageLabel(tag: String): String =
        when {
            tag.startsWith("zh", ignoreCase = true) -> "中文"
            tag.startsWith("en", ignoreCase = true) -> "English"
            else -> "System"
        }

    fun biometricTimeoutLabel(seconds: Int): String =
        when {
            seconds <= 0 -> "Immediate"
            seconds < 60 -> "$seconds sec"
            seconds % 3600 == 0 -> "${seconds / 3600} hr"
            seconds % 60 == 0 -> "${seconds / 60} min"
            else -> "${seconds / 60}m ${seconds % 60}s"
        }

    fun syncIntervalLabel(minutes: Int): String =
        when {
            minutes <= 15 -> "15 min"
            minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60} hr"
            minutes > 60 -> "${minutes / 60}h ${minutes % 60}m"
            else -> "$minutes min"
        }

    fun svgAdaptationLabel(modeKey: String): String =
        when (modeKey.uppercase()) {
            "SMART_INVERT" -> "Smart Invert"
            "OFF" -> "Off"
            else -> "Auto"
        }

    fun codeFontSizeLabel(codeFontSizeSp: Int): String =
        when (codeFontSizeSp.coerceIn(11, 18)) {
            in 11..12 -> "Small text"
            in 13..14 -> "Medium text"
            in 15..16 -> "Large text"
            else -> "Extra-large text"
        }
}
