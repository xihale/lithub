package com.lithub.android.feature.user

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GistFileItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.ZenModeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GistDetailZenChromeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun longGist(): GistSummary =
        GistSummary(
            id = "gist-zen-1",
            description = "Long Zen Gist",
            isPublic = true,
            files =
                listOf(
                    GistFileItem(
                        filename = "zen.kt",
                        language = "Kotlin",
                        size = 4096L,
                        content = List(100) { index -> "val line$index = \"item $index\"" }.joinToString("\n"),
                    ),
                ),
        )

    @Test
    fun gistDetailScreen_collapsesTopBarInZenModeAndRestoresOnScrollUpAndZenOff() {
        var zenMode by mutableStateOf(ZenModeConfig.Default)
        var isLoading by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme(reducedMotion = true, zenMode = zenMode) {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    GistDetailScreen(
                        gist = longGist(),
                        isLoading = isLoading,
                        errorMessage = null,
                        onRetry = {},
                        onOpenUrl = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val initialTitleBounds = composeRule.onNodeWithText("zen.kt").getBoundsInRoot()
        assertTrue(initialTitleBounds.bottom > 0.dp)

        composeRule.onRoot().performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
        }
        composeRule.waitForIdle()
        val collapsedBounds = composeRule.onNodeWithText("zen.kt").getBoundsInRoot()
        assertTrue(
            "Expected Gist title to collapse on downward scroll in Zen mode",
            collapsedBounds.bottom < initialTitleBounds.bottom,
        )

        composeRule.onRoot().performTouchInput {
            swipeDown(startY = top + 180f, endY = bottom * 0.85f, durationMillis = 150)
        }
        composeRule.waitForIdle()
        val restoredBounds = composeRule.onNodeWithText("zen.kt").getBoundsInRoot()
        assertEquals(initialTitleBounds.bottom.value, restoredBounds.bottom.value, 1f)

        // When Zen mode is off, top bar stays fixed on downward scroll
        composeRule.runOnIdle { zenMode = ZenModeConfig.Off }
        composeRule.waitForIdle()
        composeRule.onRoot().performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
        }
        composeRule.waitForIdle()
        val zenOffBounds = composeRule.onNodeWithText("zen.kt").getBoundsInRoot()
        assertEquals(initialTitleBounds.bottom.value, zenOffBounds.bottom.value, 1f)
    }

    @Test
    fun gistDetailScreen_keepsTopBarVisibleDuringEmptyStateInZenMode() {
        composeRule.setContent {
            LitHubTheme(reducedMotion = true, zenMode = ZenModeConfig.Default) {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    GistDetailScreen(
                        gist =
                            GistSummary(
                                id = "gist-empty-1",
                                description = "Empty Zen Gist",
                                isPublic = true,
                                files = emptyList(),
                            ),
                        isLoading = false,
                        errorMessage = null,
                        onRetry = {},
                        onOpenUrl = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val initialBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()

        composeRule.onRoot().performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
        }
        composeRule.waitForIdle()
        val afterSwipeBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
        assertEquals(initialBounds.bottom.value, afterSwipeBounds.bottom.value, 1f)
    }
}
