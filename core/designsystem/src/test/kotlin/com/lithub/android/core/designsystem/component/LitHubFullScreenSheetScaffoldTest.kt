package com.lithub.android.core.designsystem.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubFullScreenSheetScaffoldTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun fullScreenSheetScaffold_cleanBackDismissalViaNavAndSystemBack() {
        var backCount = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubFullScreenSheetScaffold(
                    title = "File history",
                    subtitle = "README.md · main",
                    onBack = { backCount++ },
                ) { padding ->
                    Text("History body", modifier = Modifier.padding(padding))
                }
            }
        }

        composeRule.onNodeWithText("File history").assertIsDisplayed()
        composeRule.onNodeWithText("README.md · main").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(1, backCount)

        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertEquals(2, backCount)
    }

    @Test
    fun fullScreenSheetScaffold_disablesNavigationAndBackWhileBusy() {
        var backCount = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubFullScreenSheetScaffold(
                    title = "Run workflow",
                    onBack = { backCount++ },
                    backEnabled = false,
                    navigationIcon = LitHubIcons.Close,
                    navigationContentDescription = "Close",
                    navigationEnabled = false,
                ) { padding ->
                    Text("Busy body", modifier = Modifier.padding(padding))
                }
            }
        }

        composeRule.onNodeWithContentDescription("Close").assertIsNotEnabled()
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertEquals(0, backCount)
    }

    @Test
    fun fullScreenSheetScaffold_rendersCustomTitleContentTopBarBannerAndSnackbarHost() {
        composeRule.setContent {
            LitHubTheme {
                val snackbarHostState = remember { SnackbarHostState() }
                LaunchedEffect(Unit) {
                    snackbarHostState.showSnackbar("Copied logs")
                }

                LitHubFullScreenSheetScaffold(
                    title = "Fallback title",
                    onBack = {},
                    titleContent = {
                        Row {
                            Text("Custom Status Title")
                        }
                    },
                    topBarBanner = {
                        Text("Inline error banner")
                    },
                    snackbarHost = {
                        LitHubSnackbarHost(hostState = snackbarHostState)
                    },
                ) { padding ->
                    Text("Sheet body", modifier = Modifier.padding(padding))
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Custom Status Title").assertIsDisplayed()
        composeRule.onNodeWithText("Fallback title").assertDoesNotExist()
        composeRule.onNodeWithText("Inline error banner").assertIsDisplayed()
        composeRule.onNodeWithText("Copied logs").assertIsDisplayed()
    }
}
