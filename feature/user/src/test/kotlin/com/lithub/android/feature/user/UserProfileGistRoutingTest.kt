package com.lithub.android.feature.user

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GistFileItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.UserProfileDetail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UserProfileGistRoutingTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tappingGistInUserProfile_invokesOnOpenGistWithoutInlineOverlay_andMutationVersionRefreshesList() {
        val initialGist =
            GistSummary(
                id = "gist-abc-123",
                ownerLogin = "octocat",
                description = "Initial Gist Title",
                isPublic = true,
                files = listOf(GistFileItem(filename = "hello.kt", language = "Kotlin", size = 12L)),
            )
        val updatedGist = initialGist.copy(description = "Updated Gist Title")
        val repo = GistRoutingFakeRepository(gists = listOf(initialGist))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val openedGists = mutableListOf<Pair<String, String?>>()
        var gistMutationVersion by mutableIntStateOf(0)

        try {
            val vm = UserProfileViewModel(repo, scope)
            composeRule.setContent {
                LitHubTheme {
                    UserProfileScreen(
                        username = "octocat",
                        onBack = {},
                        onRepoClick = { _, _ -> },
                        onUserClick = {},
                        onOpenGist = { gistId, owner -> openedGists += gistId to owner },
                        initialTab = UserProfileTab.GISTS,
                        gistMutationVersion = gistMutationVersion,
                        viewModel = vm,
                    )
                }
            }

            composeRule.onNodeWithText("Initial Gist Title").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            assertEquals(listOf("gist-abc-123" to "octocat"), openedGists)
            assertNull(vm.uiState.value.selectedGist)
            assertEquals(1, repo.getUserGistsCallCount)

            // Simulate returning from GistDetailRoute after editing the gist
            repo.gists = listOf(updatedGist)
            gistMutationVersion++
            composeRule.waitForIdle()

            assertEquals(2, repo.getUserGistsCallCount)
            composeRule.onNodeWithText("Updated Gist Title").assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }
}

private class GistRoutingFakeRepository(
    var gists: List<GistSummary>,
    private val delegate: LitHubRepository =
        Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
        } as LitHubRepository,
) : LitHubRepository by delegate {
    var getUserGistsCallCount: Int = 0

    override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

    override suspend fun getUserProfile(username: String): Result<UserProfileDetail> =
        Result.success(
            UserProfileDetail(
                login = username,
                name = "The Octocat",
                avatarUrl = "",
                bio = "Mascot",
                publicRepos = 4,
                followers = 10,
                isFollowing = false,
            ),
        )

    override suspend fun getUserGists(
        username: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<GistSummary>> {
        getUserGistsCallCount++
        return Result.success(PagedResult(items = gists, page = 1, hasNextPage = false))
    }
}
