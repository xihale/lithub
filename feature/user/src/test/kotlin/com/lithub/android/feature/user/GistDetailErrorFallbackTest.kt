package com.lithub.android.feature.user

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubError
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GistDetailErrorFallbackTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun gistDetailScreen_errorEmpty_opensCanonicalGhesGistUrlWhenHtmlUrlIsBlank() {
        val openedExternalUrls = mutableListOf<String>()

        composeRule.setContent {
            CompositionLocalProvider(
                LocalGitHubWebBaseUrl provides "https://git.corp.example:8443/",
                LocalExternalUrlOpener provides { url -> openedExternalUrls += url },
            ) {
                LitHubTheme {
                    GistDetailScreen(
                        gist =
                            GistSummary(
                                id = "gist #1",
                                ownerLogin = "octo cat",
                                description = "Sample snippet",
                                isPublic = true,
                                htmlUrl = "",
                                files = emptyList(),
                            ),
                        isLoading = false,
                        errorMessage = GitHubError.NotFound,
                        onRetry = {},
                        isRefreshing = false,
                        onRefresh = {},
                        onOpenUrl = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Try again").assertIsDisplayed()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(
            listOf("https://git.corp.example:8443/gist/octo%20cat/gist%20%231"),
            openedExternalUrls,
        )
    }

    @Test
    fun gistDetailScreen_errorEmpty_hidesOpenInBrowserWhenNoValidUrlExists() {
        composeRule.setContent {
            LitHubTheme {
                GistDetailScreen(
                    gist =
                        GistSummary(
                            id = "",
                            ownerLogin = "",
                            description = "Broken gist",
                            isPublic = false,
                            htmlUrl = "",
                            files = emptyList(),
                        ),
                    isLoading = false,
                    errorMessage = GitHubError.NotFound,
                    onRetry = {},
                    isRefreshing = false,
                    onRefresh = {},
                    onOpenUrl = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Try again").assertIsDisplayed()
        composeRule.onNodeWithText("Open in browser").assertDoesNotExist()
    }
}
