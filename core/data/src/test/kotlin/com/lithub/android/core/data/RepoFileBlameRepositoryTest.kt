package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.GitHubErrorException
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GraphQlRequestDto
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class RepoFileBlameRepositoryTest {
    @Test
    fun `getRepoFileBlame sends expected GraphQL variables and maps BlameRanges`() =
        runBlocking {
            var capturedRequest: GraphQlRequestDto? = null
            val repository =
                createRepository { request ->
                    capturedRequest = request
                    sampleBlameResponseJson()
                }

            val result =
                repository.getRepoFileBlame(
                    owner = " xihale ",
                    repo = " lithub ",
                    path = "/feature/repo/CodeLineSelection.kt",
                    ref = "main",
                )

            assertTrue(result.isSuccess)
            val req = capturedRequest!!
            assertTrue(req.query.contains("blame(path: \$path)"))
            assertEquals("xihale", req.variableString("owner"))
            assertEquals("lithub", req.variableString("repo"))
            assertEquals("main", req.variableString("expression"))
            assertEquals("feature/repo/CodeLineSelection.kt", req.variableString("path"))

            val ranges = result.getOrThrow()
            assertEquals(2, ranges.size)

            val first = ranges[0]
            assertEquals(1, first.startingLine)
            assertEquals(6, first.endingLine)
            assertEquals(10, first.age)
            assertEquals("e2c133cd11111111111111111111111111111111", first.commitSha)
            assertEquals("e2c133c", first.abbreviatedSha)
            assertEquals("Fix multi-line range toggle", first.messageHeadline)
            assertEquals("2026-12-26T10:00:00Z", first.committedDate)
            assertEquals("xihale", first.authorName)
            assertEquals("https://avatars.example/user-xihale.png", first.authorAvatarUrl)
            assertEquals("8a4f21b222222222222222222222222222222222", first.parentCommitSha)

            val second = ranges[1]
            assertEquals(7, second.startingLine)
            assertEquals(20, second.endingLine)
            assertEquals(10, second.age)
            assertEquals("4c19d02", second.abbreviatedSha)
            assertEquals("Fallback Author", second.authorName)
            assertEquals("https://avatars.example/fallback.png", second.authorAvatarUrl)
            assertNull(second.parentCommitSha)
        }

    private fun GraphQlRequestDto.variableString(name: String): String? =
        variables
            ?.get(name)
            ?.jsonPrimitive
            ?.content

    private fun sampleBlameResponseJson(): JsonObject =
        buildJsonObject {
            putJsonObject("data") {
                putJsonObject("repository") {
                    putJsonObject("object") {
                        putJsonObject("blame") {
                            putJsonArray("ranges") {
                                addJsonObject {
                                    put("startingLine", 1)
                                    put("endingLine", 6)
                                    put("age", 10)
                                    putJsonObject("commit") {
                                        put("oid", "e2c133cd11111111111111111111111111111111")
                                        put("abbreviatedOid", "e2c133c")
                                        put("messageHeadline", "Fix multi-line range toggle")
                                        put("committedDate", "2026-12-26T10:00:00Z")
                                        putJsonObject("author") {
                                            put("name", "Xihale Dev")
                                            put("avatarUrl", "https://avatars.example/git-xihale.png")
                                            putJsonObject("user") {
                                                put("login", "xihale")
                                                put("avatarUrl", "https://avatars.example/user-xihale.png")
                                            }
                                        }
                                        putJsonObject("parents") {
                                            putJsonArray("nodes") {
                                                addJsonObject {
                                                    put("oid", "8a4f21b222222222222222222222222222222222")
                                                }
                                            }
                                        }
                                    }
                                }
                                addJsonObject {
                                    put("startingLine", 7)
                                    put("endingLine", 20)
                                    put("age", 99)
                                    putJsonObject("commit") {
                                        put("oid", "4c19d02333333333333333333333333333333333")
                                        put("abbreviatedOid", JsonNull)
                                        put("messageHeadline", "Initial commit")
                                        put("committedDate", "2026-09-01T08:30:00Z")
                                        putJsonObject("author") {
                                            put("name", "Fallback Author")
                                            put("avatarUrl", "https://avatars.example/fallback.png")
                                            put("user", JsonNull)
                                        }
                                        putJsonObject("parents") {
                                            putJsonArray("nodes") { }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    @Test
    fun `getRepoFileBlame defaults blank ref to HEAD and handles empty ranges`() =
        runBlocking {
            var capturedRef: String? = null
            val repository =
                createRepository { request ->
                    capturedRef =
                        request.variables
                            ?.get("expression")
                            ?.jsonPrimitive
                            ?.content
                    buildJsonObject {
                        putJsonObject("data") {
                            putJsonObject("repository") {
                                put("object", JsonNull)
                            }
                        }
                    }
                }

            val result =
                repository.getRepoFileBlame(
                    owner = "xihale",
                    repo = "lithub",
                    path = "README.md",
                    ref = "   ",
                )

            assertTrue(result.isSuccess)
            assertEquals("HEAD", capturedRef)
            assertTrue(result.getOrThrow().isEmpty())
        }

    @Test
    fun `getRepoFileBlame propagates GraphQL errors as failure`() =
        runBlocking {
            val repository =
                createRepository {
                    buildJsonObject {
                        putJsonArray("errors") {
                            addJsonObject {
                                put("type", "NOT_FOUND")
                                put("message", "Could not resolve to a Repository")
                            }
                        }
                    }
                }

            val result =
                repository.getRepoFileBlame(
                    owner = "xihale",
                    repo = "missing",
                    path = "README.md",
                    ref = "main",
                )

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is GitHubErrorException)
        }

    private fun createRepository(onGraphQl: (GraphQlRequestDto) -> JsonObject): DefaultLitHubRepository {
        val api =
            Proxy.newProxyInstance(
                GitHubApiService::class.java.classLoader,
                arrayOf(GitHubApiService::class.java),
            ) { _, method, args ->
                when (method.name) {
                    "executeGraphQl" -> onGraphQl(args?.get(0) as GraphQlRequestDto)
                    else -> error("Unexpected API method: ${method.name}")
                }
            } as GitHubApiService

        val repoDao =
            Proxy.newProxyInstance(
                RepoDao::class.java.classLoader,
                arrayOf(RepoDao::class.java),
            ) { _, method, _ ->
                error("Unexpected RepoDao.${method.name}")
            } as RepoDao

        val notificationDao =
            Proxy.newProxyInstance(
                NotificationDao::class.java.classLoader,
                arrayOf(NotificationDao::class.java),
            ) { _, method, _ ->
                error("Unexpected NotificationDao.${method.name}")
            } as NotificationDao

        val preferences =
            Proxy.newProxyInstance(
                UserPreferencesStore::class.java.classLoader,
                arrayOf(UserPreferencesStore::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "getAccessToken" -> "ghp_test_token"
                    "accessTokenFlow" -> flowOf("ghp_test_token")
                    "loggedInUserFlow" -> flowOf("xihale")
                    else -> null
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
