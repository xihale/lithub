package com.lithub.android

import com.lithub.android.navigation.IssueDetailRoute
import com.lithub.android.navigation.LitHubRoute
import com.lithub.android.navigation.TabsHostKey
import com.lithub.android.profile.settings.SettingsCategory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellOfflineSyncBannerVisibilityTest {
    private val baseContext =
        ShellOfflineSyncBannerContext(
            pendingCount = 1,
            failedCount = 0,
            selectedTab = TopLevelTab.TODAY,
            isShowingDetail = false,
            isExpandedWidth = false,
            topDetailRoute = TabsHostKey,
            activeSettingsCategory = null,
        )

    @Test
    fun showsOnTopLevelTabsExceptInbox_andHidesWhenOutboxEmpty() {
        assertTrue(shouldShowShellOfflineSyncBanner(baseContext))
        assertTrue(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(pendingCount = 0, failedCount = 1, selectedTab = TopLevelTab.EXPLORE),
            ),
        )
        assertTrue(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(pendingCount = 1, failedCount = 1, selectedTab = TopLevelTab.PROFILE),
            ),
        )
        assertFalse(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(pendingCount = 2, selectedTab = TopLevelTab.INBOX),
            ),
        )
        assertFalse(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(pendingCount = 0, failedCount = 0),
            ),
        )
    }

    @Test
    fun showsOnPrDetailAndRepoDetail_suppressesOnIssueDetailAndSyncSettings() {
        assertTrue(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(
                    selectedTab = TopLevelTab.INBOX,
                    isShowingDetail = true,
                    topDetailRoute = LitHubRoute.PrDetail("xihale/lithub", 42),
                ),
            ),
        )
        assertTrue(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(
                    pendingCount = 0,
                    failedCount = 1,
                    isShowingDetail = true,
                    topDetailRoute = LitHubRoute.Repo("xihale", "lithub"),
                ),
            ),
        )
        assertFalse(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(
                    failedCount = 1,
                    isShowingDetail = true,
                    topDetailRoute = IssueDetailRoute("xihale", "lithub", 9),
                ),
            ),
        )
        assertFalse(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(
                    failedCount = 1,
                    selectedTab = TopLevelTab.PROFILE,
                    isShowingDetail = true,
                    topDetailRoute = LitHubRoute.Settings,
                    activeSettingsCategory = SettingsCategory.SYNC_STORAGE,
                ),
            ),
        )
        assertTrue(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(
                    pendingCount = 0,
                    failedCount = 1,
                    selectedTab = TopLevelTab.PROFILE,
                    isShowingDetail = true,
                    topDetailRoute = LitHubRoute.Settings,
                    activeSettingsCategory = SettingsCategory.NETWORK,
                ),
            ),
        )
    }

    @Test
    fun suppressesOnExpandedTwoPaneWhenInboxPaneIsVisible() {
        assertFalse(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(
                    selectedTab = TopLevelTab.INBOX,
                    isShowingDetail = true,
                    isExpandedWidth = true,
                    topDetailRoute = LitHubRoute.PrDetail("xihale/lithub", 42),
                ),
            ),
        )
        assertTrue(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(
                    selectedTab = TopLevelTab.TODAY,
                    isShowingDetail = true,
                    isExpandedWidth = true,
                    topDetailRoute = LitHubRoute.PrDetail("xihale/lithub", 42),
                ),
            ),
        )
        assertTrue(
            shouldShowShellOfflineSyncBanner(
                baseContext.copy(
                    selectedTab = TopLevelTab.INBOX,
                    isShowingDetail = true,
                    isExpandedWidth = true,
                    isDetailFullWidth = true,
                    topDetailRoute = LitHubRoute.DiffReview("xihale/lithub", 42),
                ),
            ),
        )
    }
}
