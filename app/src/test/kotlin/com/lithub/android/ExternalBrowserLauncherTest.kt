package com.lithub.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalBrowserLauncherTest {
    @Test
    fun `normalizeLaunchUrl in strict sign-in mode accepts only http and https URLs`() {
        assertEquals(
            "https://github.com/login/device",
            ExternalBrowserLauncher.normalizeLaunchUrl(
                rawUrl = "  https://github.com/login/device  ",
                requireExplicitHttpScheme = true,
            ),
        )
        assertEquals(
            "http://ghe.internal/login/oauth/authorize",
            ExternalBrowserLauncher.normalizeLaunchUrl(
                rawUrl = "http://ghe.internal/login/oauth/authorize",
                requireExplicitHttpScheme = true,
            ),
        )
        assertEquals(
            "HTTPS://GITHUB.COM/login/device",
            ExternalBrowserLauncher.normalizeLaunchUrl(
                rawUrl = "HTTPS://GITHUB.COM/login/device",
                requireExplicitHttpScheme = true,
            ),
        )
    }

    @Test
    fun `normalizeLaunchUrl in strict sign-in mode rejects blank, bare, and non-http schemes`() {
        val rejected =
            listOf(
                "",
                "   ",
                "#section",
                "https://",
                "http://   ",
                "github.com/login/device",
                "mailto:user@example.com",
                "javascript:alert(1)",
                "file:///etc/passwd",
                "intent://github.com#Intent;scheme=https;end",
                "lithub://oauth/callback",
            )
        rejected.forEach { rawUrl ->
            assertNull(
                "Expected '$rawUrl' to be rejected in strict sign-in mode",
                ExternalBrowserLauncher.normalizeLaunchUrl(
                    rawUrl = rawUrl,
                    requireExplicitHttpScheme = true,
                ),
            )
        }
    }

    @Test
    fun `normalizeLaunchUrl in standard mode prepends https for bare hosts and rejects unsafe schemes`() {
        assertEquals(
            "https://github.com/xihale/lithub",
            ExternalBrowserLauncher.normalizeLaunchUrl("github.com/xihale/lithub"),
        )
        assertEquals(
            "https://example.com/path",
            ExternalBrowserLauncher.normalizeLaunchUrl("https://example.com/path"),
        )
        assertNull(ExternalBrowserLauncher.normalizeLaunchUrl(""))
        assertNull(ExternalBrowserLauncher.normalizeLaunchUrl("   "))
        assertNull(ExternalBrowserLauncher.normalizeLaunchUrl("#heading"))
        assertNull(ExternalBrowserLauncher.normalizeLaunchUrl("javascript:alert(1)"))
        assertNull(ExternalBrowserLauncher.normalizeLaunchUrl("file:///tmp/test"))
    }

    @Test
    fun `isMailtoUrl detects mailto scheme case-insensitively`() {
        assertTrue(ExternalBrowserLauncher.isMailtoUrl("mailto:support@example.com"))
        assertTrue(ExternalBrowserLauncher.isMailtoUrl("  MAILTO:support@example.com "))
        assertFalse(ExternalBrowserLauncher.isMailtoUrl("https://github.com"))
        assertFalse(ExternalBrowserLauncher.isMailtoUrl(""))
    }

    @Test
    fun `filterExternalBrowserPackages excludes self package, android resolver, blanks, and duplicates`() {
        val filtered =
            ExternalBrowserLauncher.filterExternalBrowserPackages(
                candidatePackages =
                    listOf(
                        "com.lithub.android",
                        "android",
                        null,
                        "",
                        "   ",
                        "com.android.chrome",
                        "org.mozilla.firefox",
                        "com.android.chrome",
                    ),
                selfPackageName = "com.lithub.android",
            )

        assertEquals(listOf("com.android.chrome", "org.mozilla.firefox"), filtered)
    }

    @Test
    fun `filterExternalBrowserPackages returns empty when only self and android resolver match`() {
        val filtered =
            ExternalBrowserLauncher.filterExternalBrowserPackages(
                candidatePackages = listOf("com.lithub.android", "android"),
                selfPackageName = "com.lithub.android",
            )

        assertTrue(filtered.isEmpty())
    }

    @Test
    fun `selectExternalBrowserPackage prefers custom tabs package unless self or android`() {
        val packages = listOf("org.mozilla.firefox", "com.android.chrome")

        assertEquals(
            "com.android.chrome",
            ExternalBrowserLauncher.selectExternalBrowserPackage(
                externalBrowserPackages = packages,
                selfPackageName = "com.lithub.android",
                customTabsPackage = "com.android.chrome",
                defaultBrowserPackage = "org.mozilla.firefox",
            ),
        )
        assertEquals(
            "org.mozilla.firefox",
            ExternalBrowserLauncher.selectExternalBrowserPackage(
                externalBrowserPackages = packages,
                selfPackageName = "com.lithub.android",
                customTabsPackage = "com.lithub.android",
                defaultBrowserPackage = "org.mozilla.firefox",
            ),
        )
        assertEquals(
            "org.mozilla.firefox",
            ExternalBrowserLauncher.selectExternalBrowserPackage(
                externalBrowserPackages = packages,
                selfPackageName = "com.lithub.android",
                customTabsPackage = "android",
                defaultBrowserPackage = "org.mozilla.firefox",
            ),
        )
    }

    @Test
    fun `selectExternalBrowserPackage selects default browser when available and falls back to first`() {
        val packages = listOf("com.android.chrome", "org.mozilla.firefox")

        assertEquals(
            "org.mozilla.firefox",
            ExternalBrowserLauncher.selectExternalBrowserPackage(
                externalBrowserPackages = packages,
                selfPackageName = "com.lithub.android",
                customTabsPackage = null,
                defaultBrowserPackage = "org.mozilla.firefox",
            ),
        )
        assertEquals(
            "com.android.chrome",
            ExternalBrowserLauncher.selectExternalBrowserPackage(
                externalBrowserPackages = packages,
                selfPackageName = "com.lithub.android",
                customTabsPackage = null,
                defaultBrowserPackage = "com.lithub.android",
            ),
        )
        assertEquals(
            "com.android.chrome",
            ExternalBrowserLauncher.selectExternalBrowserPackage(
                externalBrowserPackages = packages,
                selfPackageName = "com.lithub.android",
                customTabsPackage = null,
                defaultBrowserPackage = "android",
            ),
        )
    }

    @Test
    fun `selectExternalBrowserPackage returns null when no external browser exists`() {
        assertNull(
            ExternalBrowserLauncher.selectExternalBrowserPackage(
                externalBrowserPackages = emptyList(),
                selfPackageName = "com.lithub.android",
                customTabsPackage = "com.android.chrome",
                defaultBrowserPackage = "com.android.chrome",
            ),
        )
    }
}
