package com.lithub.android.feature.user

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.UserProfileDetail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class UserGistsAndCommentsPaginationTest {
    private fun createScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Test
    fun userProfile_loadMoreGists_appendsDedupsRecoversAndResetsOnRefresh() {
        var failNextGistsPage = false
        val repo =
            fakeRepository(
                onGetUserGists = { page ->
                    if (page > 1 && failNextGistsPage) {
                        failNextGistsPage = false
                        Result.failure(IOException("gists error"))
                    } else if (page == 1) {
                        Result.success(
                            PagedResult(
                                items = listOf(sampleGist("g1"), sampleGist("g2")),
                                page = 1,
                                hasNextPage = true,
                            ),
                        )
                    } else {
                        Result.success(
                            PagedResult(
                                items = listOf(sampleGist("g2"), sampleGist("g3")),
                                page = 2,
                                hasNextPage = false,
                            ),
                        )
                    }
                },
            )
        val scope = createScope()
        try {
            val vm = UserProfileViewModel(repo, scope)
            vm.load("octocat", initialTab = UserProfileTab.GISTS)

            val page1 = vm.uiState.value
            assertEquals(listOf("g1", "g2"), page1.gists.map { it.id })
            assertEquals(1, page1.gistsPage)
            assertTrue(page1.hasMoreGists)

            failNextGistsPage = true
            vm.loadMoreGists()
            val failed = vm.uiState.value
            assertNotNull(failed.gistsLoadMoreError)
            assertTrue(failed.hasMoreGists)
            assertEquals(listOf("g1", "g2"), failed.gists.map { it.id })

            vm.loadMoreGists()
            val page2 = vm.uiState.value
            assertNull(page2.gistsLoadMoreError)
            assertFalse(page2.hasMoreGists)
            assertEquals(2, page2.gistsPage)
            assertEquals(listOf("g1", "g2", "g3"), page2.gists.map { it.id })

            vm.refresh()
            val refreshed = vm.uiState.value
            assertEquals(1, refreshed.gistsPage)
            assertTrue(refreshed.hasMoreGists)
            assertEquals(listOf("g1", "g2"), refreshed.gists.map { it.id })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun userProfile_loadMoreGistComments_appendsDedupsAndRecovers() {
        var failNextCommentsPage = false
        val repo =
            fakeRepository(
                onGetGistDetail = { Result.success(sampleGist("g1")) },
                onGetGistComments = { page ->
                    if (page > 1 && failNextCommentsPage) {
                        failNextCommentsPage = false
                        Result.failure(IOException("comments error"))
                    } else if (page == 1) {
                        Result.success(
                            PagedResult(
                                items = listOf(sampleComment(1L), sampleComment(2L)),
                                page = 1,
                                hasNextPage = true,
                            ),
                        )
                    } else {
                        Result.success(
                            PagedResult(
                                items = listOf(sampleComment(2L), sampleComment(3L)),
                                page = 2,
                                hasNextPage = false,
                            ),
                        )
                    }
                },
            )
        val scope = createScope()
        try {
            val vm = UserProfileViewModel(repo, scope)
            vm.openGist(sampleGist("g1"))

            val page1 = vm.uiState.value
            assertEquals(listOf(1L, 2L), page1.gistComments.map { it.id })
            assertEquals(1, page1.gistCommentsPage)
            assertTrue(page1.hasMoreGistComments)

            failNextCommentsPage = true
            vm.loadMoreGistComments()
            val failed = vm.uiState.value
            assertNotNull(failed.gistCommentsLoadMoreError)
            assertTrue(failed.hasMoreGistComments)

            vm.loadMoreGistComments()
            val page2 = vm.uiState.value
            assertNull(page2.gistCommentsLoadMoreError)
            assertFalse(page2.hasMoreGistComments)
            assertEquals(2, page2.gistCommentsPage)
            assertEquals(listOf(1L, 2L, 3L), page2.gistComments.map { it.id })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun gistDetailViewModel_loadMoreComments_appendsDedupsAndRecovers() {
        var failNextCommentsPage = false
        val repo =
            fakeRepository(
                onGetGistDetail = { Result.success(sampleGist("g1")) },
                onGetGistComments = { page ->
                    if (page > 1 && failNextCommentsPage) {
                        failNextCommentsPage = false
                        Result.failure(IOException("comments error"))
                    } else if (page == 1) {
                        Result.success(
                            PagedResult(
                                items = listOf(sampleComment(10L), sampleComment(11L)),
                                page = 1,
                                hasNextPage = true,
                            ),
                        )
                    } else {
                        Result.success(
                            PagedResult(
                                items = listOf(sampleComment(11L), sampleComment(12L)),
                                page = 2,
                                hasNextPage = false,
                            ),
                        )
                    }
                },
            )
        val scope = createScope()
        try {
            val vm = GistDetailViewModel(repo, fakeAuthRepository(), scope)
            vm.load(gistId = "g1", owner = "octocat")

            val page1 = vm.uiState.value
            assertEquals(listOf(10L, 11L), page1.comments.map { it.id })
            assertEquals(1, page1.commentsPage)
            assertTrue(page1.hasMoreComments)

            failNextCommentsPage = true
            vm.loadMoreComments()
            val failed = vm.uiState.value
            assertNotNull(failed.commentsLoadMoreError)
            assertTrue(failed.hasMoreComments)

            vm.loadMoreComments()
            val page2 = vm.uiState.value
            assertNull(page2.commentsLoadMoreError)
            assertFalse(page2.hasMoreComments)
            assertEquals(2, page2.commentsPage)
            assertEquals(listOf(10L, 11L, 12L), page2.comments.map { it.id })
        } finally {
            scope.cancel()
        }
    }

    private fun sampleGist(id: String) =
        GistSummary(
            id = id,
            ownerLogin = "octocat",
            description = "Gist $id",
            isPublic = true,
            commentsCount = 2,
            htmlUrl = "https://gist.github.com/octocat/$id",
        )

    private fun sampleComment(id: Long) =
        GistCommentItem(
            id = id,
            authorLogin = "alice",
            body = "Comment $id",
            createdAt = "2026-01-01T00:00:00Z",
        )

    private fun fakeAuthRepository(): AuthRepository {
        val authStateFlow: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(
                    user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = ""),
                ),
            )
        return Proxy.newProxyInstance(
            AuthRepository::class.java.classLoader,
            arrayOf(AuthRepository::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getAuthState" -> authStateFlow
                else -> error("Unexpected AuthRepository call: ${method.name}")
            }
        } as AuthRepository
    }

    private fun fakeRepository(
        onGetUserGists: (page: Int) -> Result<PagedResult<GistSummary>> = {
            Result.success(PagedResult(emptyList(), page = it, hasNextPage = false))
        },
        onGetGistDetail: () -> Result<GistSummary> = { Result.success(sampleGist("g1")) },
        onGetGistComments: (page: Int) -> Result<PagedResult<GistCommentItem>> = {
            Result.success(PagedResult(emptyList(), page = it, hasNextPage = false))
        },
    ): LitHubRepository {
        val delegate =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected LitHubRepository call: ${method.name}")
            } as LitHubRepository
        return object : LitHubRepository by delegate {
            override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

            override suspend fun getUserProfile(username: String): Result<UserProfileDetail> =
                Result.success(
                    UserProfileDetail(
                        login = username,
                        name = "Octocat",
                        avatarUrl = "",
                        type = "User",
                    ),
                )

            override suspend fun getUserGists(
                username: String,
                page: Int,
                perPage: Int,
            ): Result<PagedResult<GistSummary>> = onGetUserGists(page)

            override suspend fun getGistDetail(gistId: String): Result<GistSummary> = onGetGistDetail()

            override suspend fun getGistComments(
                gistId: String,
                page: Int,
                perPage: Int,
            ): Result<PagedResult<GistCommentItem>> = onGetGistComments(page)
        }
    }
}
