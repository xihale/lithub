package com.lithub.android.feature.repo

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.GitHubError
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoCodeErrorFallbackTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codeBrowserScreen_failedInitialFileLoad_targetsBlobUrlWithLineAnchorInErrorAndTopBar() {
        val openedExternalUrls = mutableListOf<String>()
        val fallbackUrls = mutableListOf<String>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel =
            RepoCodePowerViewModel(
                repository = noopRepoProxy(),
                customScope = scope,
            )
        val expectedUrl = "https://git.corp.example:8443/acme/service/blob/feature/nav/src/App.kt#L12-L24"

        try {
            composeRule.setContent {
                CompositionLocalProvider(
                    LocalGitHubWebBaseUrl provides "https://git.corp.example:8443/",
                    LocalExternalUrlOpener provides { url -> openedExternalUrls += url },
                ) {
                    LitHubTheme {
                        CodeBrowserScreen(
                            owner = "acme",
                            repoName = "service",
                            branch = "feature/nav",
                            browserState =
                                RepoCodeBrowserState(
                                    currentPath = "",
                                    entries = persistentListOf(),
                                    selectedFile = null,
                                    isLoading = false,
                                    isRefreshing = false,
                                    errorMessage = GitHubError.NotFound,
                                    targetStartLine = 12,
                                    targetEndLine = 24,
                                ),
                            initialFilePath = "src/App.kt",
                            onNavigateUp = {},
                            onNavigateToPath = {},
                            onOpenItem = {},
                            onRetry = {},
                            onRefresh = {},
                            onCopyFile = {},
                            onOpenInBrowser = { fallbackUrls += it },
                            powerViewModel = powerViewModel,
                        )
                    }
                }
            }

            composeRule.onNodeWithText("Try again").assertIsDisplayed()
            composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

            composeRule.onNodeWithContentDescription("More options").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("Copy URL").assertIsDisplayed()
            composeRule
                .onNode(hasText("Open in browser") and hasAnyAncestor(isPopup()))
                .assertIsDisplayed()
                .performClick()

            assertEquals(listOf(expectedUrl, expectedUrl), openedExternalUrls)
            assertEquals(emptyList<String>(), fallbackUrls)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun codeBrowserScreen_failedDirectoryLoad_targetsTreeUrlInErrorState() {
        val openedExternalUrls = mutableListOf<String>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel =
            RepoCodePowerViewModel(
                repository = noopRepoProxy(),
                customScope = scope,
            )

        try {
            composeRule.setContent {
                CompositionLocalProvider(
                    LocalGitHubWebBaseUrl provides "https://git.corp.example/",
                    LocalExternalUrlOpener provides { url -> openedExternalUrls += url },
                ) {
                    LitHubTheme {
                        CodeBrowserScreen(
                            owner = "acme",
                            repoName = "service",
                            branch = "main",
                            browserState =
                                RepoCodeBrowserState(
                                    currentPath = "docs/guides",
                                    entries = persistentListOf(),
                                    selectedFile = null,
                                    isLoading = false,
                                    isRefreshing = false,
                                    errorMessage = GitHubError.Timeout,
                                ),
                            onNavigateUp = {},
                            onNavigateToPath = {},
                            onOpenItem = {},
                            onRetry = {},
                            onRefresh = {},
                            onCopyFile = {},
                            onOpenInBrowser = {},
                            powerViewModel = powerViewModel,
                        )
                    }
                }
            }

            composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()
            assertEquals(
                listOf("https://git.corp.example/acme/service/tree/main/docs/guides"),
                openedExternalUrls,
            )
        } finally {
            scope.cancel()
        }
    }

    private fun noopRepoProxy(): LitHubRepository =
        Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            when (method.returnType) {
                java.lang.Boolean.TYPE -> false
                java.lang.Integer.TYPE -> 0
                java.lang.Long.TYPE -> 0L
                else -> null
            }
        } as LitHubRepository
}
