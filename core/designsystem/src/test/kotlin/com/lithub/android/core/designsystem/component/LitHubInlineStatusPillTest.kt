package com.lithub.android.core.designsystem.component

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubExtendedColors
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubInlineStatusPillTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun defaultErrorTone_attachesPoliteLiveRegion_andOmitsRetryWhenNull() {
        composeRule.setContent {
            LitHubTheme {
                LitHubInlineStatusPill(
                    message = "Unable to save profile",
                )
            }
        }

        composeRule
            .onNodeWithText("Unable to save profile")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test
    fun warningToneWithTitle_rendersTitleAndMessageWithPoliteLiveRegion() {
        composeRule.setContent {
            LitHubTheme {
                LitHubInlineStatusPill(
                    title = "Session expired",
                    message = "Please sign in again to continue.",
                    tone = LitHubInlineStatusTone.Warning,
                    maxLines = Int.MAX_VALUE,
                )
            }
        }

        composeRule
            .onNodeWithText("Session expired")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule
            .onNodeWithText("Please sign in again to continue.")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun blankTitle_isNotRendered() {
        composeRule.setContent {
            LitHubTheme {
                LitHubInlineStatusPill(
                    title = "   ",
                    message = "Sync failed",
                )
            }
        }

        composeRule.onNodeWithText("Sync failed").assertIsDisplayed()
        composeRule.onNodeWithText("   ").assertDoesNotExist()
    }

    @Test
    fun retryAction_meets48dpMinimumTouchTarget_andInvokesCallback() {
        var retryClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubInlineStatusPill(
                    message = "Failed to load star lists",
                    onRetry = { retryClicks++ },
                    retryLabel = "Try again",
                )
            }
        }

        val retryButton = composeRule.onNodeWithText("Try again")
        retryButton
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, retryClicks)
    }

    @Test
    fun resolveInlineStatusColors_mapsErrorAndWarningTonesToSemanticTokens() {
        var lightExtended: LitHubExtendedColors? = null
        var darkExtended: LitHubExtendedColors? = null

        composeRule.setContent {
            LitHubTheme(darkTheme = false) {
                lightExtended = LitHubTheme.extendedColors
            }
            LitHubTheme(darkTheme = true) {
                darkExtended = LitHubTheme.extendedColors
            }
        }
        composeRule.waitForIdle()

        val light = requireNotNull(lightExtended)
        val dark = requireNotNull(darkExtended)

        val lightError = resolveInlineStatusColors(light, LitHubInlineStatusTone.Error)
        assertEquals(light.coral, lightError.iconTint)
        assertEquals(light.coralContainer.copy(alpha = 0.75f), lightError.containerColor)

        val lightWarning = resolveInlineStatusColors(light, LitHubInlineStatusTone.Warning)
        assertEquals(light.amber, lightWarning.iconTint)
        assertEquals(light.amberContainer.copy(alpha = 0.75f), lightWarning.containerColor)

        val darkError = resolveInlineStatusColors(dark, LitHubInlineStatusTone.Error)
        assertEquals(dark.coral, darkError.iconTint)
        assertEquals(dark.coralContainer.copy(alpha = 0.72f), darkError.containerColor)

        val darkWarning = resolveInlineStatusColors(dark, LitHubInlineStatusTone.Warning)
        assertEquals(dark.amber, darkWarning.iconTint)
        assertEquals(dark.amberContainer.copy(alpha = 0.72f), darkWarning.containerColor)
    }

    @Test
    fun inlineStatusPill_defaultRetryLabel_rendersEnglishRetry() {
        var retryClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubInlineStatusPill(
                    message = "Failed to load",
                    onRetry = { retryClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    @Config(sdk = [35], qualifiers = "zh")
    fun inlineStatusPill_defaultRetryLabel_rendersLocalizedChineseRetry() {
        var retryClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubInlineStatusPill(
                    message = "加载失败",
                    onRetry = { retryClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("重试").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
        assertEquals(1, retryClicks)
    }

    @Test
    fun sectionErrorRow_defaultRetryLabel_rendersEnglishRetry() {
        var retryClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubSectionErrorRow(
                    title = "Couldn't load section",
                    message = "Network error",
                    onRetry = { retryClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    @Config(sdk = [35], qualifiers = "zh")
    fun sectionErrorRow_defaultRetryLabel_rendersLocalizedChineseRetry() {
        var retryClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubSectionErrorRow(
                    title = "无法加载该部分",
                    message = "网络错误",
                    onRetry = { retryClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("重试").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
        assertEquals(1, retryClicks)
    }
}
