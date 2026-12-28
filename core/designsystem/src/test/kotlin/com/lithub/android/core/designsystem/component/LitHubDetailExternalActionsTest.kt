package com.lithub.android.core.designsystem.component

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LitHubDetailExternalActionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setActionsContent(content: @Composable (ClipboardFeedbackHost) -> Unit) {
        composeRule.setContent {
            LitHubTheme(reducedMotion = true) {
                val snackbarHostState = remember { SnackbarHostState() }
                val coroutineScope = rememberCoroutineScope()
                val feedbackHost =
                    remember(coroutineScope, snackbarHostState) {
                        ClipboardFeedbackHost(
                            coroutineScope = coroutineScope,
                            snackbarHostState = snackbarHostState,
                        )
                    }
                Scaffold(
                    snackbarHost = { LitHubSnackbarHost(hostState = snackbarHostState) },
                ) { innerPadding ->
                    Row(modifier = Modifier.padding(innerPadding)) {
                        content(feedbackHost)
                    }
                }
            }
        }
    }

    @Test
    fun nonBlankUrl_rendersShareCopyUrlAndOpenInBrowserWith48dpTargetsAndFeedback() {
        val url = "https://github.com/xihale/lithub/compare/main...feature"
        var sharedUrl: String? = null
        var openedUrl: String? = null
        setActionsContent { feedbackHost ->
            LitHubDetailExternalActions(
                url = url,
                copyLabel = "Comparison URL",
                shareSubject = "xihale/lithub",
                feedbackHost = feedbackHost,
                onShare = { sharedUrl = it },
                onOpenInBrowser = { openedUrl = it },
            )
        }

        val shareButton = composeRule.onNodeWithContentDescription("Share")
        shareButton.assertIsDisplayed()
        shareButton.assertTouchWidthIsEqualTo(LitHubMinTouchTargetSize)
        shareButton.assertTouchHeightIsEqualTo(LitHubMinTouchTargetSize)
        shareButton.performClick()
        assertEquals(url, sharedUrl)

        val moreButton = composeRule.onNodeWithContentDescription("More options")
        moreButton.assertIsDisplayed()
        moreButton.assertTouchWidthIsEqualTo(LitHubMinTouchTargetSize)
        moreButton.assertTouchHeightIsEqualTo(LitHubMinTouchTargetSize)
        moreButton.performClick()

        composeRule.onNodeWithText("Copy URL").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        val clipboard =
            ApplicationProvider
                .getApplicationContext<Context>()
                .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals(
            url,
            clipboard.primaryClip
                ?.getItemAt(0)
                ?.text
                ?.toString(),
        )
        composeRule.onNodeWithText("Copied $url").assertIsDisplayed()

        moreButton.performClick()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()
        assertEquals(url, openedUrl)
    }

    @Test
    fun overflowOnlyMode_rendersShareInOverflowAlongsideLeadingAndTrailingItems() {
        val url = "https://github.com/xihale/lithub/blob/main/README.md"
        var sharedUrl: String? = null
        var leadingClicked = 0
        var trailingClicked = 0
        setActionsContent { feedbackHost ->
            LitHubDetailExternalActions(
                url = url,
                copyLabel = "File URL",
                feedbackHost = feedbackHost,
                onOpenInBrowser = {},
                showShareButton = false,
                onShare = { sharedUrl = it },
                leadingMenuItems = { dismiss ->
                    LitHubDropdownMenuItem(
                        text = "Copy file",
                        leadingIcon = LitHubIcons.ContentCopy,
                        onClick = {
                            dismiss()
                            leadingClicked++
                        },
                    )
                },
                trailingMenuItems = { dismiss ->
                    LitHubDropdownMenuItem(
                        text = "Delete file",
                        leadingIcon = LitHubIcons.DeleteOutline,
                        destructive = true,
                        onClick = {
                            dismiss()
                            trailingClicked++
                        },
                    )
                },
            )
        }

        composeRule.onNodeWithContentDescription("Share").assertDoesNotExist()
        val moreButton = composeRule.onNodeWithContentDescription("More options")
        moreButton.performClick()
        composeRule.onNodeWithText("Copy file").assertIsDisplayed()
        composeRule.onNodeWithText("Share").assertIsDisplayed().performClick()
        assertEquals(url, sharedUrl)

        moreButton.performClick()
        composeRule.onNodeWithText("Copy file").performClick()
        assertEquals(1, leadingClicked)

        moreButton.performClick()
        composeRule.onNodeWithText("Delete file").performClick()
        assertEquals(1, trailingClicked)
    }

    @Test
    fun blankUrlWithoutExtraMenuItems_rendersNothing() {
        setActionsContent { feedbackHost ->
            LitHubDetailExternalActions(
                url = "   ",
                copyLabel = "URL",
                feedbackHost = feedbackHost,
                onOpenInBrowser = {},
            )
        }

        composeRule.onNodeWithContentDescription("Share").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("More options").assertDoesNotExist()
    }
}
