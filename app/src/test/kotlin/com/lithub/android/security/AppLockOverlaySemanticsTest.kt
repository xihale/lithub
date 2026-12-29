package com.lithub.android.security

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppLockOverlaySemanticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appLockOverlay_exposesPoliteLiveRegionOnBiometricErrorText() {
        var errorMessage by mutableStateOf<UiText?>(null)

        composeRule.setContent {
            LitHubTheme {
                AppLockOverlayContent(
                    errorMessage = errorMessage,
                    onUnlockClick = {},
                )
            }
        }

        composeRule.runOnIdle {
            errorMessage = UiText.DynamicString("Authentication failed. Try again.")
        }
        composeRule.waitForIdle()

        composeRule
            .onNodeWithText("Authentication failed. Try again.")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}
