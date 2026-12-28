package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.NotificationFlagProjection
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.RepoSummaryProjection
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubDependabotAdvisoryDto
import com.lithub.android.core.network.GitHubDependabotAlertDto
import com.lithub.android.core.network.GitHubDependabotDependencyDto
import com.lithub.android.core.network.GitHubDependabotPackageDto
import com.lithub.android.core.network.GitHubGistCommentDto
import com.lithub.android.core.network.GitHubGistDto
import com.lithub.android.core.network.GitHubGistFileDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GraphQlRequestDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Headers
import okhttp3.Protocol
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.lang.reflect.Proxy

class PaginationContractTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun fakeApi(handler: (methodName: String, args: Array<Any?>?) -> Any?): GitHubApiService =
        Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, args ->
            handler(method.name, args)
        } as GitHubApiService

    private fun <T> responseWithLink(
        body: T,
        linkHeader: String? = null,
    ): Response<T> {
        val headersBuilder = Headers.Builder()
        if (linkHeader != null) headersBuilder.add("Link", linkHeader)
        val raw =
            okhttp3.Response
                .Builder()
                .code(200)
                .message("OK")
                .protocol(Protocol.HTTP_1_1)
                .request(Request.Builder().url("https://api.github.com/test").build())
                .headers(headersBuilder.build())
                .build()
        return Response.success(body, raw)
    }

    private fun newRepo(api: GitHubApiService): DefaultLitHubRepository =
        DefaultLitHubRepository(
            repoDao = NoOpRepoDao(),
            notificationDao = NoOpNotificationDao(),
            preferences = FakePreferences(),
            apiService = api,
            okHttpClient = null,
        )

    @Test
    fun `getRepoDiscussions sends after cursor, parses pageInfo, caches page 1, and skips cache on page 2`() =
        runBlocking {
            val capturedRequests = mutableListOf<GraphQlRequestDto>()
            val api =
                fakeApi { methodName, args ->
                    assertEquals("executeGraphQl", methodName)
                    val req = args!![0] as GraphQlRequestDto
                    capturedRequests.add(req)
                    val after =
                        req.variables
                            ?.get("after")
                            ?.jsonPrimitive
                            ?.content
                    json.decodeFromString<JsonObject>(discussionsPayload(after))
                }

            val repo = newRepo(api)
            val page1 = repo.getRepoDiscussions("octo", "repo").getOrThrow()
            assertEquals(listOf("D_1"), page1.items.map { it.id })
            assertTrue(page1.hasNextPage)
            assertEquals("cursor_page_1", page1.endCursor)
            assertEquals(1, capturedRequests.size)
            assertTrue(capturedRequests[0].query.contains("\$after: String"))

            // Second page-1 request hits memory cache
            val cachedPage1 = repo.getRepoDiscussions("octo", "repo").getOrThrow()
            assertEquals(listOf("D_1"), cachedPage1.items.map { it.id })
            assertEquals(1, capturedRequests.size)

            // Page 2 with after cursor bypasses cache and forwards $after
            val page2 = repo.getRepoDiscussions("octo", "repo", after = "cursor_page_1").getOrThrow()
            assertEquals(listOf("D_2"), page2.items.map { it.id })
            assertFalse(page2.hasNextPage)
            assertEquals("cursor_page_2", page2.endCursor)
            assertEquals(2, capturedRequests.size)
            assertEquals(
                "cursor_page_1",
                capturedRequests[1]
                    .variables
                    ?.get("after")
                    ?.jsonPrimitive
                    ?.content,
            )

            // Page-1 cache remains intact after page-2 fetch
            val stillCachedPage1 = repo.getRepoDiscussions("octo", "repo").getOrThrow()
            assertEquals(listOf("D_1"), stillCachedPage1.items.map { it.id })
            assertEquals(2, capturedRequests.size)
        }

    private fun discussionsPayload(after: String?): String =
        if (after == null) {
            """
            {
              "data": {
                "repository": {
                  "discussions": {
                    "pageInfo": { "hasNextPage": true, "endCursor": "cursor_page_1" },
                    "nodes": [
                      {
                        "id": "D_1", "number": 1, "title": "First discussion",
                        "url": "https://github.com/octo/repo/discussions/1",
                        "createdAt": "2026-01-01T00:00:00Z", "updatedAt": "2026-01-01T00:00:00Z",
                        "isAnswered": false, "upvoteCount": 2,
                        "author": { "login": "alice", "avatarUrl": "" },
                        "category": { "id": "DIC_1", "name": "Q&A", "emoji": "", "isAnswerable": true },
                        "comments": { "totalCount": 0 }
                      }
                    ]
                  }
                }
              }
            }
            """.trimIndent()
        } else {
            """
            {
              "data": {
                "repository": {
                  "discussions": {
                    "pageInfo": { "hasNextPage": false, "endCursor": "cursor_page_2" },
                    "nodes": [
                      {
                        "id": "D_2", "number": 2, "title": "Second discussion",
                        "url": "https://github.com/octo/repo/discussions/2",
                        "createdAt": "2026-01-02T00:00:00Z", "updatedAt": "2026-01-02T00:00:00Z",
                        "isAnswered": true, "upvoteCount": 5,
                        "author": { "login": "bob", "avatarUrl": "" },
                        "category": { "id": "DIC_1", "name": "Q&A", "emoji": "", "isAnswerable": true },
                        "comments": { "totalCount": 1 }
                      }
                    ]
                  }
                }
              }
            }
            """.trimIndent()
        }

    @Test
    fun `getUserGists forwards page param, parses Link header, caches page 1, and skips cache on page 2`() =
        runBlocking {
            val requestedPages = mutableListOf<Int>()
            val api =
                fakeApi { methodName, args ->
                    assertEquals("getUserGists", methodName)
                    val page = args!![2] as Int
                    requestedPages.add(page)
                    val dto =
                        GitHubGistDto(
                            id = "gist_$page",
                            description = "Gist $page",
                            public = true,
                            comments = 0,
                            htmlUrl = "https://gist.github.com/octo/gist_$page",
                            owner = GitHubOwnerDto(login = "octo"),
                            files = mapOf("file.kt" to GitHubGistFileDto(filename = "file.kt")),
                        )
                    val link =
                        if (page == 1) {
                            """<https://api.github.com/users/octo/gists?per_page=30&page=2>; rel="next""""
                        } else {
                            """<https://api.github.com/users/octo/gists?per_page=30&page=1>; rel="prev""""
                        }
                    responseWithLink(listOf(dto), link)
                }

            val repo = newRepo(api)
            val page1 = repo.getUserGists("octo", page = 1).getOrThrow()
            assertEquals(listOf("gist_1"), page1.items.map { it.id })
            assertEquals(1, page1.page)
            assertTrue(page1.hasNextPage)
            assertEquals(listOf(1), requestedPages)

            // Page 1 cached
            val cached = repo.getUserGists("octo", page = 1).getOrThrow()
            assertEquals(listOf("gist_1"), cached.items.map { it.id })
            assertEquals(listOf(1), requestedPages)

            // Page 2 skips cache
            val page2 = repo.getUserGists("octo", page = 2).getOrThrow()
            assertEquals(listOf("gist_2"), page2.items.map { it.id })
            assertEquals(2, page2.page)
            assertFalse(page2.hasNextPage)
            assertEquals(listOf(1, 2), requestedPages)
        }

    @Test
    fun `getDependabotAlerts forwards after cursor and parses Link after cursor`() =
        runBlocking {
            val capturedAfters = mutableListOf<String?>()
            val api =
                fakeApi { methodName, args ->
                    assertEquals("getDependabotAlerts", methodName)
                    val after = args!![4] as String?
                    capturedAfters.add(after)
                    val alertNumber = if (after == null) 1 else 2
                    val dto =
                        GitHubDependabotAlertDto(
                            number = alertNumber,
                            state = "open",
                            dependency =
                                GitHubDependabotDependencyDto(
                                    pkg = GitHubDependabotPackageDto(name = "pkg-$alertNumber", ecosystem = "maven"),
                                ),
                            securityAdvisory =
                                GitHubDependabotAdvisoryDto(
                                    summary = "Alert $alertNumber",
                                    severity = "high",
                                ),
                        )
                    val link =
                        if (after == null) {
                            """<https://api.github.com/repos/octo/repo/dependabot/alerts?""" +
                                """per_page=50&after=cursor%3Dnext>; rel="next""""
                        } else {
                            """<https://api.github.com/repos/octo/repo/dependabot/alerts?""" +
                                """per_page=50&before=prev>; rel="prev""""
                        }
                    responseWithLink(listOf(dto), link)
                }

            val repo = newRepo(api)
            val page1 = repo.getDependabotAlerts("octo", "repo").getOrThrow()
            assertEquals(listOf(1), page1.items.map { it.number })
            assertTrue(page1.hasNextPage)
            assertEquals("cursor=next", page1.endCursor)

            val page2 = repo.getDependabotAlerts("octo", "repo", after = page1.endCursor).getOrThrow()
            assertEquals(listOf(2), page2.items.map { it.number })
            assertFalse(page2.hasNextPage)
            assertNull(page2.endCursor)
            assertEquals(listOf(null, "cursor=next"), capturedAfters)
        }

    @Test
    fun `getGistComments forwards page param and parses Link rel next`() =
        runBlocking {
            val requestedPages = mutableListOf<Int>()
            val api =
                fakeApi { methodName, args ->
                    assertEquals("getGistComments", methodName)
                    val page = args!![2] as Int
                    requestedPages.add(page)
                    val dto =
                        GitHubGistCommentDto(
                            id = page.toLong(),
                            body = "Comment $page",
                            user = GitHubOwnerDto(login = "alice"),
                            createdAt = "2026-01-01T00:00:00Z",
                        )
                    val link =
                        if (page == 1) {
                            """<https://api.github.com/gists/g1/comments?per_page=50&page=2>; rel="next""""
                        } else {
                            """<https://api.github.com/gists/g1/comments?per_page=50&page=1>; rel="prev""""
                        }
                    responseWithLink(listOf(dto), link)
                }

            val repo = newRepo(api)
            val page1 = repo.getGistComments("g1", page = 1).getOrThrow()
            assertEquals(listOf(1L), page1.items.map { it.id })
            assertEquals(1, page1.page)
            assertTrue(page1.hasNextPage)

            val page2 = repo.getGistComments("g1", page = 2).getOrThrow()
            assertEquals(listOf(2L), page2.items.map { it.id })
            assertEquals(2, page2.page)
            assertFalse(page2.hasNextPage)
            assertEquals(listOf(1, 2), requestedPages)
        }

    private class NoOpRepoDao : RepoDao {
        private val state = MutableStateFlow<List<RepoEntity>>(emptyList())

        override fun observeAll(): Flow<List<RepoEntity>> = state

        override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> = MutableStateFlow(emptyList())

        override fun observeCount(): Flow<Int> = MutableStateFlow(0)

        override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> = MutableStateFlow(emptyList())

        override fun observeByFullName(
            owner: String,
            name: String,
        ): Flow<RepoEntity?> = MutableStateFlow(null)

        override suspend fun getAllOnce(): List<RepoEntity> = emptyList()

        override suspend fun getByFullName(
            owner: String,
            name: String,
        ): RepoEntity? = null

        override suspend fun upsertAll(repos: List<RepoEntity>) = Unit

        override suspend fun toggleStar(repoId: String) = Unit

        override suspend fun clearAllPinned() = Unit

        override suspend fun unpinNotIn(pinnedIds: List<String>) = Unit

        override suspend fun pinIds(pinnedIds: List<String>) = Unit

        override suspend fun count(): Int = 0

        override suspend fun deleteAll() = Unit
    }

    private class NoOpNotificationDao : NotificationDao {
        private val state = MutableStateFlow<List<NotificationEntity>>(emptyList())

        override fun observeAll(): Flow<List<NotificationEntity>> = state

        override fun observeUnreadCount(): Flow<Int> = MutableStateFlow(0)

        override suspend fun getAllOnce(): List<NotificationEntity> = emptyList()

        override suspend fun getFlagsByIds(ids: List<String>): List<NotificationFlagProjection> = emptyList()

        override suspend fun upsertAll(notifications: List<NotificationEntity>) = Unit

        override suspend fun markDone(id: String) = Unit

        override suspend fun unmarkDone(id: String) = Unit

        override suspend fun toggleSaved(id: String) = Unit

        override suspend fun markRead(id: String) = Unit

        override suspend fun markUnread(id: String) = Unit

        override suspend fun markDoneIds(ids: List<String>) = Unit

        override suspend fun markReadIds(ids: List<String>) = Unit

        override suspend fun markUnreadIds(ids: List<String>) = Unit

        override suspend fun toggleSavedIds(ids: List<String>) = Unit

        override suspend fun markAllRead() = Unit

        override suspend fun count(): Int = 0

        override suspend fun deleteAll() = Unit
    }

    private class FakePreferences : UserPreferencesStore {
        override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
        override val cachedUserFlow: Flow<GitHubUser?> = MutableStateFlow(null)
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)

        override suspend fun setThemeMode(mode: ThemeMode) = Unit

        override suspend fun setCodeTheme(theme: CodeTheme) = Unit

        override suspend fun getAccessToken(): String = "ghp_test"

        override suspend fun setAccessToken(token: String?) = Unit

        override suspend fun setOAuthClientId(clientId: String?) = Unit

        override suspend fun setCachedUser(user: GitHubUser?) = Unit

        override suspend fun getPendingPkceSession(): PendingPkceSession? = null

        override suspend fun setPendingPkceSession(session: PendingPkceSession?) = Unit

        override suspend fun clearAuthSession() = Unit
    }
}
