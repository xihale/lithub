package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubSearchIssueItemDto
import com.lithub.android.core.network.GitHubSearchIssuesResponseDto
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Protocol
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response
import java.lang.reflect.Proxy

class RepoIssuesSearchPagedTest {
    @Test
    fun `buildRepoIssuesSearchQuery handles null true and false isPullRequest`() {
        assertEquals(
            "repo:octocat/hello crash",
            buildRepoIssuesSearchQuery(owner = "octocat", repo = "hello", isPullRequest = null, query = "crash"),
        )
        assertEquals(
            "repo:octocat/hello is:pr crash",
            buildRepoIssuesSearchQuery(owner = "octocat", repo = "hello", isPullRequest = true, query = "crash"),
        )
        assertEquals(
            "repo:octocat/hello is:issue crash",
            buildRepoIssuesSearchQuery(owner = "octocat", repo = "hello", isPullRequest = false, query = "crash"),
        )
    }

    @Test
    fun `searchRepoIssuesPaged omits type filter when null and forwards clamped perPage`() =
        runBlocking {
            val capturedCalls = mutableListOf<Pair<String?, Int?>>()
            val items = sampleMixedSearchItems()
            val repo =
                newRepository { method, args ->
                    when (method) {
                        "searchIssuesPaged" -> {
                            capturedCalls += (args?.getOrNull(0) as? String) to (args?.getOrNull(3) as? Int)
                            okResponse(GitHubSearchIssuesResponseDto(totalCount = items.size, items = items))
                        }

                        else -> error("Unexpected API call: $method")
                    }
                }

            val defaultResult =
                repo.searchRepoIssuesPaged(owner = "octocat", repo = "hello", query = "crash").getOrThrow()
            val clampedResults =
                listOf(8, 0, 250).map { perPage ->
                    repo
                        .searchRepoIssuesPaged(
                            owner = "octocat",
                            repo = "hello",
                            isPullRequest = null,
                            query = "crash",
                            page = 1,
                            perPage = perPage,
                        ).getOrThrow()
                }

            assertEquals(
                listOf(
                    "repo:octocat/hello crash" to 30,
                    "repo:octocat/hello crash" to 8,
                    "repo:octocat/hello crash" to 1,
                    "repo:octocat/hello crash" to 100,
                ),
                capturedCalls,
            )
            assertEquals(listOf(false, true), defaultResult.items.map { it.isPullRequest })
            assertEquals(listOf(false, true), clampedResults.first().items.map { it.isPullRequest })
        }

    private fun sampleMixedSearchItems(): List<GitHubSearchIssueItemDto> =
        listOf(
            GitHubSearchIssueItemDto(
                id = 301L,
                number = 44,
                title = "Fix crash",
                state = "open",
                user = GitHubOwnerDto(login = "alice"),
                repositoryUrl = "https://api.github.com/repos/octocat/hello",
            ),
            GitHubSearchIssueItemDto(
                id = 302L,
                number = 45,
                title = "Patch crash",
                state = "open",
                user = GitHubOwnerDto(login = "bob"),
                repositoryUrl = "https://api.github.com/repos/octocat/hello",
                pullRequest =
                    buildJsonObject {
                        put("url", "https://api.github.com/repos/octocat/hello/pulls/45")
                    },
            ),
        )

    private fun <T> okResponse(body: T): Response<T> {
        val raw =
            okhttp3.Response
                .Builder()
                .code(200)
                .message("OK")
                .protocol(Protocol.HTTP_1_1)
                .request(Request.Builder().url("https://api.github.com/test").build())
                .build()
        return Response.success(body, raw)
    }

    private fun newRepository(handler: (method: String, args: Array<out Any?>?) -> Any?): DefaultLitHubRepository {
        val api =
            Proxy.newProxyInstance(
                GitHubApiService::class.java.classLoader,
                arrayOf(GitHubApiService::class.java),
            ) { _, method, args ->
                handler(method.name, args)
            } as GitHubApiService
        val repoDao =
            Proxy.newProxyInstance(
                RepoDao::class.java.classLoader,
                arrayOf(RepoDao::class.java),
            ) { _, _, _ -> error("Unexpected RepoDao call") } as RepoDao
        val notificationDao =
            Proxy.newProxyInstance(
                NotificationDao::class.java.classLoader,
                arrayOf(NotificationDao::class.java),
            ) { _, _, _ -> error("Unexpected NotificationDao call") } as NotificationDao
        val preferences =
            Proxy.newProxyInstance(
                UserPreferencesStore::class.java.classLoader,
                arrayOf(UserPreferencesStore::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "getAuthToken" -> flowOf("ghp_test")
                    "toString" -> "FakePreferences"
                    "hashCode" -> 0
                    "equals" -> false
                    else -> flowOf<Any>()
                }
            } as UserPreferencesStore
        return DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = preferences,
            apiService = api,
        )
    }
}
