package com.lithub.android.profile

import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.SvgAdaptationMode
import com.lithub.android.core.designsystem.component.SvgDarkModeRewriter
import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.profile.settings.SETTINGS_CODE_PREVIEW_SAMPLE
import com.lithub.android.profile.settings.SettingsCategory
import com.lithub.android.profile.settings.SettingsFormatters
import com.lithub.android.profile.settings.SettingsGroup
import com.lithub.android.profile.settings.SettingsSvgPreviewSamples
import com.lithub.android.profile.settings.codeThemeSwatches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsFormattersAndStateTest {

    @Test
    fun allCategoriesBelongToExactlyOneGroupInPriorityOrder() {
        val grouped = SettingsGroup.entries.flatMap { it.categories }
        assertEquals(SettingsCategory.entries.size, grouped.size)
        assertEquals(SettingsCategory.entries.toSet(), grouped.toSet())
        assertEquals(
            listOf(
                SettingsGroup.CORE,
                SettingsGroup.CONNECTIVITY,
                SettingsGroup.MAINTENANCE,
            ),
            SettingsGroup.entries,
        )
        assertEquals(
            listOf(
                SettingsCategory.ZEN,
                SettingsCategory.APPEARANCE,
                SettingsCategory.READING,
                SettingsCategory.ACCOUNTS,
            ),
            SettingsGroup.CORE.categories,
        )
        assertEquals(
            listOf(
                SettingsCategory.NETWORK,
                SettingsCategory.SYNC,
                SettingsCategory.PRIVACY,
            ),
            SettingsGroup.CONNECTIVITY.categories,
        )
        assertEquals(
            listOf(
                SettingsCategory.STORAGE,
                SettingsCategory.ABOUT,
            ),
            SettingsGroup.MAINTENANCE.categories,
        )
    }

    @Test
    fun codeAndSvgPreviewSamplesAreRichAndAdaptProperly() {
        val codeLines = SETTINGS_CODE_PREVIEW_SAMPLE.lines()
        assertTrue("Expected >= 10 lines in code preview", codeLines.size >= 10)
        assertTrue("Expected at least one long line (> 75 chars) for word wrap preview", codeLines.any { it.length > 75 })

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
            "Dark · Pure Black · Dynamic Color · 中文",
            SettingsFormatters.appearanceSummary(
                themeMode = ThemeMode.DARK,
                pureBlackDarkMode = true,
                dynamicColor = true,
                appLanguageTag = "zh",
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
    fun readingSummaryFormatsCodeAndSvgAdaptation() {
        assertEquals(
            "Tokyo Night · 15sp · SVG Smart Invert · Wrap on",
            SettingsFormatters.readingSummary(
                codeTheme = CodeTheme.TOKYO_NIGHT,
                codeFontSizeSp = 15,
                svgAdaptationKey = UserPreferencesDataStore.SVG_ADAPTATION_SMART_INVERT,
                codeWordWrapDefault = true,
            ),
        )
        assertEquals(
            "Vitesse · 11sp · SVG Off",
            SettingsFormatters.readingSummary(
                codeTheme = CodeTheme.VITESSE,
                codeFontSizeSp = 8,
                svgAdaptationKey = UserPreferencesDataStore.SVG_ADAPTATION_OFF,
                codeWordWrapDefault = false,
            ),
        )
    }

    @Test
    fun syncAndNetworkSummariesReflectLiveState() {
        assertEquals(
            "Every 15 min · 3 pending",
            SettingsFormatters.syncSummary(
                backgroundSyncEnabled = true,
                backgroundSyncIntervalMinutes = 15,
                pendingActionsCount = 3,
            ),
        )
        assertEquals(
            "Background off",
            SettingsFormatters.syncSummary(
                backgroundSyncEnabled = false,
                backgroundSyncIntervalMinutes = 60,
                pendingActionsCount = 0,
            ),
        )
        assertEquals(
            "DoH on · SNI off · ghe.example.com",
            SettingsFormatters.networkSummary(
                dohEnabled = true,
                sniDisguiseEnabled = false,
                activeHost = "ghe.example.com",
            ),
        )
    }

    @Test
    fun privacyStorageAndAccountsSummariesFormatCorrectly() {
        assertEquals(
            "Biometric (5 min) · Privacy screen on",
            SettingsFormatters.privacySummary(
                biometricLockEnabled = true,
                biometricLockTimeoutSeconds = 300,
                privacyScreenEnabled = true,
            ),
        )
        assertEquals(
            "1.5 MB · 12 repos · 4 in memory",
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
}
