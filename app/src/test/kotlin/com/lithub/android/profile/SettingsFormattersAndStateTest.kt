package com.lithub.android.profile

import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.SvgAdaptationMode
import com.lithub.android.core.designsystem.component.SvgDarkModeRewriter
import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.profile.settings.ADVANCED_SETTINGS_CATEGORIES
import com.lithub.android.profile.settings.BIOMETRIC_TIMEOUT_STOPS
import com.lithub.android.profile.settings.SETTINGS_CODE_PREVIEW_SAMPLE
import com.lithub.android.profile.settings.SYNC_INTERVAL_STOPS
import com.lithub.android.profile.settings.SettingsCategory
import com.lithub.android.profile.settings.SettingsFormatters
import com.lithub.android.profile.settings.SettingsGroup
import com.lithub.android.profile.settings.SettingsSvgPreviewSamples
import com.lithub.android.profile.settings.codeThemeSwatches
import com.lithub.android.profile.settings.magneticDetentPosition
import com.lithub.android.profile.settings.nearestBiometricTimeoutIndex
import com.lithub.android.profile.settings.nearestSyncIntervalIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsFormattersAndStateTest {

    @Test
    fun allCategoriesBelongToPrimaryGroupsOrAdvancedDisclosure() {
        val primary = SettingsGroup.entries.flatMap { it.categories }
        val allDestinations = primary + ADVANCED_SETTINGS_CATEGORIES
        assertEquals(6, primary.size)
        assertEquals(2, ADVANCED_SETTINGS_CATEGORIES.size)
        assertEquals(SettingsCategory.entries.size, allDestinations.size)
        assertEquals(SettingsCategory.entries.toSet(), allDestinations.toSet())
        assertEquals(
            listOf(
                SettingsGroup.PERSONALIZE,
                SettingsGroup.ACCOUNT_AND_APP,
            ),
            SettingsGroup.entries,
        )
        assertEquals(
            listOf(
                SettingsCategory.ZEN,
                SettingsCategory.APPEARANCE_READING,
                SettingsCategory.WIDGETS,
            ),
            SettingsGroup.PERSONALIZE.categories,
        )
        assertEquals(
            listOf(
                SettingsCategory.ACCOUNTS,
                SettingsCategory.PRIVACY,
                SettingsCategory.SYNC_STORAGE,
            ),
            SettingsGroup.ACCOUNT_AND_APP.categories,
        )
        assertEquals(
            listOf(
                SettingsCategory.NETWORK,
                SettingsCategory.ABOUT,
            ),
            ADVANCED_SETTINGS_CATEGORIES,
        )
    }

    @Test
    fun codeAndSvgPreviewSamplesAreRichAndAdaptProperly() {
        val codeLines = SETTINGS_CODE_PREVIEW_SAMPLE.lines()
        assertTrue("Expected >= 10 lines in code preview", codeLines.size >= 10)
        assertTrue(
            "Expected at least one long line (> 75 chars) for word wrap preview",
            codeLines.any {
                it.length > 75
            },
        )

        val diagramXml = SettingsSvgPreviewSamples.forcedLightDiagramSvg.decodeToString()
        val adaptedDiagram = SvgDarkModeRewriter.adapt(diagramXml, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)
        assertTrue(adaptedDiagram.contains("#0969da", ignoreCase = true))
        assertTrue(adaptedDiagram != diagramXml)

        val monoXml = SettingsSvgPreviewSamples.monochromeIconSvg.decodeToString()
        val adaptedMono = SvgDarkModeRewriter.adapt(monoXml, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)
        assertTrue(adaptedMono != monoXml)

        val badgeXml = SettingsSvgPreviewSamples.shieldsBadgeSvg.decodeToString()
        val adaptedBadge = SvgDarkModeRewriter.adapt(badgeXml, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)
        assertEquals(badgeXml, adaptedBadge)
    }

    @Test
    fun profileUiStateHasExpectedNewPreferenceDefaults() {
        val state = ProfileUiState()
        assertFalse(state.pureBlackDarkMode)
        assertEquals(UserPreferencesDataStore.SVG_ADAPTATION_AUTO, state.svgDarkModeAdaptation)
        assertTrue(state.hapticFeedbackEnabled)
        assertTrue(state.openLinksInCustomTabs)
        assertFalse(state.reducedMotionEnabled)
        assertEquals(UserPreferencesDataStore.CONTRAST_STANDARD, state.themeContrast)
        assertEquals(UserPreferencesDataStore.START_TAB_TODAY, state.defaultStartTab)
        assertEquals(ZenModeConfig.Default, state.zenMode)
        assertTrue(state.zenMode.enabled)
        assertEquals(4, state.zenMode.activePillarCount)
        assertEquals(StoredAccount.DEFAULT_HOST, state.activeHost)
        assertEquals(StoredAccount.DEFAULT_API_BASE_URL, state.activeApiBaseUrl)
    }

    @Test
    fun appearanceSummaryFormatsActiveFlagsCleanly() {
        assertEquals(
            "Dark · Pure Black · Dynamic Color · Status bar hidden · 中文",
            SettingsFormatters.appearanceSummary(
                themeMode = ThemeMode.DARK,
                pureBlackDarkMode = true,
                dynamicColor = true,
                appLanguageTag = "zh",
                hideStatusBar = true,
            ),
        )
        assertEquals(
            "System",
            SettingsFormatters.appearanceSummary(
                themeMode = ThemeMode.SYSTEM,
                pureBlackDarkMode = false,
                dynamicColor = false,
                appLanguageTag = "",
            ),
        )
    }

    @Test
    fun readingAndMergedAppearanceSummariesUsePlainLanguage() {
        assertEquals(
            "Light · Vitesse · Medium text",
            SettingsFormatters.appearanceAndReadingSummary(
                themeMode = ThemeMode.LIGHT,
                codeTheme = CodeTheme.VITESSE,
                codeFontSizeSp = 13,
            ),
        )
        assertEquals(
            "Dark · Pure Black · Tokyo Night · Large text · 中文",
            SettingsFormatters.appearanceAndReadingSummary(
                themeMode = ThemeMode.DARK,
                codeTheme = CodeTheme.TOKYO_NIGHT,
                codeFontSizeSp = 15,
                pureBlackDarkMode = true,
                appLanguageTag = "zh",
            ),
        )
        assertEquals(
            "Tokyo Night · Large text · Dark-mode diagrams · Word wrap",
            SettingsFormatters.readingSummary(
                codeTheme = CodeTheme.TOKYO_NIGHT,
                codeFontSizeSp = 15,
                svgAdaptationKey = UserPreferencesDataStore.SVG_ADAPTATION_SMART_INVERT,
                codeWordWrapDefault = true,
            ),
        )
        assertEquals(
            "Vitesse · Small text · Original diagrams",
            SettingsFormatters.readingSummary(
                codeTheme = CodeTheme.VITESSE,
                codeFontSizeSp = 8,
                svgAdaptationKey = UserPreferencesDataStore.SVG_ADAPTATION_OFF,
                codeWordWrapDefault = false,
            ),
        )
    }

    @Test
    fun syncAndNetworkSummariesUsePlainLanguage() {
        assertEquals(
            "Every 15 min · 3 pending",
            SettingsFormatters.syncSummary(
                backgroundSyncEnabled = true,
                backgroundSyncIntervalMinutes = 15,
                pendingActionsCount = 3,
            ),
        )
        assertEquals(
            "Manual sync",
            SettingsFormatters.syncSummary(
                backgroundSyncEnabled = false,
                backgroundSyncIntervalMinutes = 60,
                pendingActionsCount = 0,
            ),
        )
        assertEquals(
            "Every 1 hr · 1.5 MB saved",
            SettingsFormatters.syncAndStorageSummary(
                backgroundSyncEnabled = true,
                backgroundSyncIntervalMinutes = 60,
                pendingActionsCount = 0,
                stats = CacheStorageStats(
                    httpCacheBytes = 512L * 1024L,
                    imageCacheBytes = 1024L * 1024L,
                    memoryEntryCount = 4,
                ),
            ),
        )
        assertEquals(
            "Encrypted DNS · ghe.example.com",
            SettingsFormatters.networkSummary(
                dohEnabled = true,
                sniDisguiseEnabled = false,
                activeHost = "ghe.example.com",
            ),
        )
        assertEquals(
            "Encrypted DNS · Connection privacy · github.com",
            SettingsFormatters.networkSummary(
                dohEnabled = true,
                sniDisguiseEnabled = true,
                activeHost = "github.com",
            ),
        )
        assertEquals(
            "Standard connection · github.com",
            SettingsFormatters.networkSummary(
                dohEnabled = false,
                sniDisguiseEnabled = false,
                activeHost = "",
            ),
        )
    }

    @Test
    fun privacyStorageAndAccountsSummariesFormatCorrectly() {
        assertEquals(
            "Biometric lock (5 min) · Screenshots blocked",
            SettingsFormatters.privacySummary(
                biometricLockEnabled = true,
                biometricLockTimeoutSeconds = 300,
                privacyScreenEnabled = true,
            ),
        )
        assertEquals(
            "1.5 MB saved · 12 repos",
            SettingsFormatters.storageSummary(
                stats = CacheStorageStats(
                    httpCacheBytes = 512L * 1024L,
                    imageCacheBytes = 1024L * 1024L,
                    memoryEntryCount = 4,
                ),
                cachedRepoCount = 12,
            ),
        )
        assertEquals(
            "@octocat · 2 accounts · 1 saved reply",
            SettingsFormatters.accountsSummary(
                activeAccountLogin = "octocat",
                accountCount = 2,
                savedRepliesCount = 1,
            ),
        )
    }

    @Test
    fun hubSummariesContainNoTechnicalJargon() {
        val summaries = listOf(
            SettingsFormatters.appearanceAndReadingSummary(ThemeMode.LIGHT, CodeTheme.VITESSE, 13),
            SettingsFormatters.readingSummary(CodeTheme.VITESSE, 13, "AUTO", true),
            SettingsFormatters.syncAndStorageSummary(
                backgroundSyncEnabled = true,
                backgroundSyncIntervalMinutes = 60,
                pendingActionsCount = 2,
                stats = CacheStorageStats(httpCacheBytes = 1024L, imageCacheBytes = 2048L, memoryEntryCount = 12),
            ),
            SettingsFormatters.storageSummary(
                stats = CacheStorageStats(httpCacheBytes = 1024L, imageCacheBytes = 2048L, memoryEntryCount = 12),
                cachedRepoCount = 3,
            ),
            SettingsFormatters.networkSummary(dohEnabled = true, sniDisguiseEnabled = true, activeHost = "github.com"),
            SettingsFormatters.privacySummary(
                biometricLockEnabled = true,
                biometricLockTimeoutSeconds = 60,
                privacyScreenEnabled = true,
            ),
        )
        val forbidden = listOf("DoH", "SNI", "SVG", "13sp", "in memory", "FLAG_SECURE")
        summaries.forEach { summary ->
            forbidden.forEach { term ->
                assertFalse("Summary '$summary' should not contain '$term'", summary.contains(term, ignoreCase = true))
            }
        }
    }

    @Test
    fun formatCacheBytesHandlesBytesKbAndMb() {
        assertEquals("0 B", SettingsFormatters.formatCacheBytes(-5L))
        assertEquals("512 B", SettingsFormatters.formatCacheBytes(512L))
        assertEquals("2.0 KB", SettingsFormatters.formatCacheBytes(2048L))
        assertEquals("2.0 MB", SettingsFormatters.formatCacheBytes(2L * 1024L * 1024L))
    }

    @Test
    fun labelHelpersNormalizeUnknownValuesToDefaults() {
        assertEquals("Auto", SettingsFormatters.svgAdaptationLabel("unknown"))
        assertEquals("Standard", SettingsFormatters.contrastLabel("unknown"))
        assertEquals("Today", SettingsFormatters.startTabLabel("unknown"))
        assertEquals("Profile", SettingsFormatters.startTabLabel("PROFILE"))
        assertEquals("English", SettingsFormatters.languageLabel("en-US"))
        assertEquals("System", SettingsFormatters.languageLabel(""))
    }

    @Test
    fun codeThemeSwatchesProvideThreeColorsForEveryTheme() {
        CodeTheme.entries.forEach { theme ->
            assertEquals(3, codeThemeSwatches(theme, isDark = false).size)
            assertEquals(3, codeThemeSwatches(theme, isDark = true).size)
        }
    }

    @Test
    fun zenModeSummaryFormatsActivePillarsAndStates() {
        assertEquals(
            "On · All 4 pillars active",
            SettingsFormatters.zenModeSummary(ZenModeConfig.Default),
        )
        assertEquals(
            "On · 2 of 4 pillars",
            SettingsFormatters.zenModeSummary(ZenModeConfig.Reader),
        )
        assertEquals(
            "On · No pillars enabled",
            SettingsFormatters.zenModeSummary(
                ZenModeConfig(
                    enabled = true,
                    hideSocialMetrics = false,
                    minimalistUi = false,
                    immersiveReading = false,
                    focusFiltering = false,
                ),
            ),
        )
        assertEquals(
            "Off",
            SettingsFormatters.zenModeSummary(ZenModeConfig.Off),
        )
    }

    @Test
    fun biometricTimeoutStopsAndFormatterCoverFullRange() {
        assertEquals("Immediate", SettingsFormatters.biometricTimeoutLabel(-10))
        assertEquals("Immediate", SettingsFormatters.biometricTimeoutLabel(0))
        assertEquals("15 sec", SettingsFormatters.biometricTimeoutLabel(15))
        assertEquals("30 sec", SettingsFormatters.biometricTimeoutLabel(30))
        assertEquals("1 min", SettingsFormatters.biometricTimeoutLabel(60))
        assertEquals("2 min", SettingsFormatters.biometricTimeoutLabel(120))
        assertEquals("5 min", SettingsFormatters.biometricTimeoutLabel(300))
        assertEquals("15 min", SettingsFormatters.biometricTimeoutLabel(900))
        assertEquals("30 min", SettingsFormatters.biometricTimeoutLabel(1800))
        assertEquals("1 hr", SettingsFormatters.biometricTimeoutLabel(3600))
        assertEquals("1m 30s", SettingsFormatters.biometricTimeoutLabel(90))

        // Stops strictly ascending from Immediate to 1 hour.
        val seconds = BIOMETRIC_TIMEOUT_STOPS.map { it.seconds }
        assertEquals(0, seconds.first())
        assertEquals(3600, seconds.last())
        assertTrue(seconds.zipWithNext().all { (a, b) -> a < b })

        // Nearest mapping handles bounds and ties (ties prefer shorter, safer duration).
        assertEquals(0, nearestBiometricTimeoutIndex(-5))
        assertEquals(0, nearestBiometricTimeoutIndex(0))
        assertEquals(2, nearestBiometricTimeoutIndex(45)) // equidistant between 30s (2) and 60s (3)
        assertEquals(3, nearestBiometricTimeoutIndex(60))
        assertEquals(BIOMETRIC_TIMEOUT_STOPS.lastIndex, nearestBiometricTimeoutIndex(7200))
    }

    @Test
    fun syncIntervalStopsAndNearestIndexMatchSliderContract() {
        assertEquals("15 min", SettingsFormatters.syncIntervalLabel(15))
        assertEquals("30 min", SettingsFormatters.syncIntervalLabel(30))
        assertEquals("1 hr", SettingsFormatters.syncIntervalLabel(60))
        assertEquals("24 hr", SettingsFormatters.syncIntervalLabel(1440))
        assertEquals("1h 30m", SettingsFormatters.syncIntervalLabel(90))

        val minutes = SYNC_INTERVAL_STOPS.map { it.minutes }
        assertEquals(15, minutes.first())
        assertEquals(1440, minutes.last())
        assertTrue(minutes.zipWithNext().all { (a, b) -> a < b })

        assertEquals(0, nearestSyncIntervalIndex(5))
        assertEquals(0, nearestSyncIntervalIndex(15))
        assertEquals(1, nearestSyncIntervalIndex(30))
        assertEquals(3, nearestSyncIntervalIndex(60))
        assertEquals(SYNC_INTERVAL_STOPS.lastIndex, nearestSyncIntervalIndex(2880))
    }

    @Test
    fun magneticDetentPositionSnapsInWellsAndIsContinuous() {
        val count = BIOMETRIC_TIMEOUT_STOPS.size
        // Exact stop stays pinned.
        assertEquals(0f, magneticDetentPosition(0f, count), 0.0001f)
        assertEquals(3f, magneticDetentPosition(3f, count), 0.0001f)
        assertEquals((count - 1).toFloat(), magneticDetentPosition(99f, count), 0.0001f)

        // Inside magnetic well, displacement is strongly damped.
        val slightlyOff = magneticDetentPosition(3.15f, count, snapRadius = 0.22f)
        assertTrue("Expected strong pull toward stop 3, got $slightlyOff", slightlyOff < 3.02f)

        // Midpoint joins cleanly at 3.5.
        assertEquals(3.5f, magneticDetentPosition(3.5f, count, snapRadius = 0.22f), 0.0001f)

        // Monotonic across entire range.
        var prev = magneticDetentPosition(0f, count)
        for (step in 1..200) {
            val raw = (step / 200f) * (count - 1)
            val current = magneticDetentPosition(raw, count)
            assertTrue("Expected monotonic position at $raw: $current >= $prev", current >= prev)
            prev = current
        }
    }
}
