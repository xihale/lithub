package com.lithub.android.feature.user

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistFileItem
import com.lithub.android.core.model.GistSummary
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GistMarkdownRoutingTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun gistCommentTimelineAndComposerPreview_routeLinksAndMentionsInApp() {
        val openedUrls = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()
        val gist =
            GistSummary(
                id = "gist-routing-1",
                description = "Routing test gist",
                isPublic = true,
                files =
                    listOf(
                        GistFileItem(
                            filename = "note.kt",
                            language = "Kotlin",
                            size = 16L,
                            content = "val ok = true",
                        ),
                    ),
            )
        val comments =
            persistentListOf(
                GistCommentItem(
                    id = 101L,
                    authorLogin = "alice",
                    body = "[Gist Doc](https://ghe.example.com/xihale/lithub/issues/7)\n\n@ghe-teammate",
                ),
            )

        composeRule.setContent {
            LitHubTheme {
                GistDetailScreen(
                    gist = gist,
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onOpenUrl = { openedUrls += it },
                    onBack = {},
                    onUserClick = { clickedUsers += it },
                    comments = comments,
                )
            }
        }

        composeRule.onNodeWithText("Gist Doc").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@ghe-teammate").assertIsDisplayed().performClick()

        composeRule
            .onNode(hasSetTextAction())
            .performTextInput("[Preview Link](https://ghe.example.com/xihale/lithub/pull/8)\n\n@preview-user")
        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Preview Link").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@preview-user").assertIsDisplayed().performClick()

        assertEquals(
            listOf(
                "https://ghe.example.com/xihale/lithub/issues/7",
                "https://ghe.example.com/xihale/lithub/pull/8",
            ),
            openedUrls,
        )
        assertEquals(listOf("ghe-teammate", "preview-user"), clickedUsers)
    }
}
