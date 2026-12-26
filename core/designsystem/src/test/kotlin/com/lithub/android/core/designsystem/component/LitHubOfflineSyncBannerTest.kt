package com.lithub.android.core.designsystem.component

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LitHubOfflineSyncBannerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pendingOnly_rendersMessageWith48dpTouchTargetAndInvokesClick() {
        var clicks = 0
        composeRule.setContent {
            LitHubTheme(reducedMotion = true) {
                LitHubOfflineSyncBanner(
                    pendingCount = 2,
                    failedCount = 0,
                    onOpenSyncSettings = { clicks++ },
                )
            }
        }

        val bannerNode = composeRule.onNodeWithText("2 offline changes waiting to sync")
        bannerNode.assertIsDisplayed()
        bannerNode.assertHeightIsAtLeast(LitHubMinTouchTargetSize)
        composeRule.onNodeWithText("Sync status").assertIsDisplayed()
        bannerNode.performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun pendingAndFailed_rendersCombinedCopyAndHidesWhenCleared() {
        var pending by mutableIntStateOf(1)
        var failed by mutableIntStateOf(2)
        composeRule.setContent {
            LitHubTheme(reducedMotion = true) {
                LitHubOfflineSyncBanner(
                    pendingCount = pending,
                    failedCount = failed,
                    onOpenSyncSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("1 queued for sync · 2 failed").assertIsDisplayed()

        composeRule.runOnIdle {
            pending = 0
            failed = 0
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1 queued for sync · 2 failed").assertDoesNotExist()
    }
}
