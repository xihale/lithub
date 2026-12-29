package com.lithub.android.core.data

import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.TransferableRepo
import com.lithub.android.core.model.TransferredIssue
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubIssueDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GraphQlRequestDto
import com.lithub.android.core.network.RepoPermissionsDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class IssuePinAndTransferRepositoryTest {
    @Test
    fun getIssueDetail_populatesIsPinnedFromGraphQl() =
        runBlocking {
            val api =
                fakeApi { method, args ->
                    when (method) {
                        "getIssue" ->
                            GitHubIssueDto(
                                id = 101L,
                                nodeId = "I_kwDO123",
                                number = 42,
                                title = "Pinned issue",
                                body = "Body",
                                state = "open",
                                user = GitHubOwnerDto(login = "xihale", avatarUrl = ""),
                            )
                        "getRepo" ->
                            GitHubRepoDto(
                                id = 1L,
                                name = "lithub",
                                fullName = "xihale/lithub",
                                owner = GitHubOwnerDto(login = "xihale", avatarUrl = ""),
                                permissions = RepoPermissionsDto(admin = true, push = true),
                            )
                        "executeGraphQl" -> {
                            val req = args?.get(0) as GraphQlRequestDto
                            assertTrue(req.query.contains("isPinned"))
                            parseJson(
                                """
                                {
                                  "data": {
                                    "repository": {
                                      "issue": {
                                        "isPinned": true
                                      }
                                    }
                                  }
                                }
                                """.trimIndent(),
                            )
                        }
                        else -> error("Unexpected API method: $method")
                    }
                }
            val repository = createRepository(api)

            val result = repository.getIssueDetail("xihale", "lithub", 42)

            assertTrue(result.isSuccess)
            val detail = checkNotNull(result.getOrNull())
            assertTrue(detail.isPinned)
            assertEquals("I_kwDO123", detail.nodeId)
        }

    @Test
    fun pinAndUnpinIssue_sendExpectedMutationsAndPropagatePinLimitError() =
        runBlocking {
            val capturedQueries = mutableListOf<GraphQlRequestDto>()
            val api =
                fakeApi { method, args ->
                    assertEquals("executeGraphQl", method)
                    val req = args?.get(0) as GraphQlRequestDto
                    capturedQueries += req
                    when {
                        req.query.contains("pinIssue(") ->
                            parseJson("""{ "data": { "pinIssue": { "issue": { "id": "I_1", "isPinned": true } } } }""")
                        req.query.contains("unpinIssue(") ->
                            parseJson(
                                """{ "data": { "unpinIssue": { "issue": { "id": "I_1", "isPinned": false } } } }""",
                            )
                        else -> error("Unexpected GraphQL query: ${req.query}")
                    }
                }
            val repository = createRepository(api)

            assertTrue(repository.pinIssue("xihale", "lithub", 42, issueNodeId = "I_1").isSuccess)
            assertTrue(repository.unpinIssue("xihale", "lithub", 42, issueNodeId = "I_1").isSuccess)
            assertEquals(2, capturedQueries.size)
            assertEquals(
                "I_1",
                capturedQueries[0]
                    .variables
                    ?.get("issueId")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(
                "I_1",
                capturedQueries[1]
                    .variables
                    ?.get("issueId")
                    ?.jsonPrimitive
                    ?.content,
            )

            val limitErrorRepo =
                createRepository(
                    api =
                        fakeApi { _, _ ->
                            parseJson(
                                """
                                {
                                  "errors": [
                                    {
                                      "message": "Maximum of 3 pinned issues allowed per repository",
                                      "type": "UNPROCESSABLE"
                                    }
                                  ]
                                }
                                """.trimIndent(),
                            )
                        },
                )
            val limitResult = limitErrorRepo.pinIssue("xihale", "lithub", 99, issueNodeId = "I_99")
            assertTrue(limitResult.isFailure)
        }

    @Test
    fun getRepoPinnedIssues_parsesUpToThreePinnedIssues() =
        runBlocking {
            val api =
                fakeApi { method, args ->
                    assertEquals("executeGraphQl", method)
                    val req = args?.get(0) as GraphQlRequestDto
                    assertTrue(req.query.contains("pinnedIssues(first: 3)"))
                    parseJson(
                        """
                        {
                          "data": {
                            "repository": {
                              "pinnedIssues": {
                                "nodes": [
                                  {
                                    "issue": {
                                      "id": "I_1",
                                      "number": 10,
                                      "title": "Roadmap 2026",
                                      "state": "OPEN",
                                      "author": { "login": "xihale", "avatarUrl": "" },
                                      "labels": { "nodes": [{ "name": "announcement" }] },
                                      "comments": { "totalCount": 7 },
                                      "updatedAt": "2026-12-01T10:00:00Z"
                                    }
                                  },
                                  {
                                    "issue": {
                                      "id": "I_2",
                                      "number": 11,
                                      "title": "Known issues",
                                      "state": "OPEN",
                                      "author": { "login": "alice", "avatarUrl": "" },
                                      "labels": { "nodes": [] },
                                      "comments": { "totalCount": 2 },
                                      "updatedAt": "2026-12-02T10:00:00Z"
                                    }
                                  }
                                ]
                              }
                            }
                          }
                        }
                        """.trimIndent(),
                    )
                }
            val repository = createRepository(api)

            val result = repository.getRepoPinnedIssues("xihale", "lithub")

            assertTrue(result.isSuccess)
            val pinned = checkNotNull(result.getOrNull())
            assertEquals(2, pinned.size)
            assertEquals(10, pinned[0].number)
            assertEquals("Roadmap 2026", pinned[0].title)
            assertEquals(listOf("announcement"), pinned[0].labels)
            assertEquals(7, pinned[0].commentsCount)
            assertEquals(11, pinned[1].number)
        }

    @Test
    fun getTransferableRepos_filtersCurrentArchivedDisabledAndReadOnlyRepos() =
        runBlocking {
            val api =
                fakeApi { _, _ ->
                    parseJson(
                        """
                        {
                          "data": {
                            "repositoryOwner": {
                              "repositories": {
                                "nodes": [
                                  {
                                    "id": "R_curr",
                                    "name": "lithub",
                                    "owner": { "login": "xihale" },
                                    "description": "Current repo",
                                    "isPrivate": false,
                                    "isArchived": false,
                                    "hasIssuesEnabled": true,
                                    "viewerPermission": "ADMIN"
                                  },
                                  {
                                    "id": "R_core",
                                    "name": "lithub-core",
                                    "owner": { "login": "xihale" },
                                    "description": "Shared sync engine",
                                    "isPrivate": false,
                                    "isArchived": false,
                                    "hasIssuesEnabled": true,
                                    "viewerPermission": "WRITE"
                                  },
                                  {
                                    "id": "R_arch",
                                    "name": "lithub-old",
                                    "owner": { "login": "xihale" },
                                    "description": "Archived",
                                    "isPrivate": false,
                                    "isArchived": true,
                                    "hasIssuesEnabled": true,
                                    "viewerPermission": "ADMIN"
                                  },
                                  {
                                    "id": "R_no_issues",
                                    "name": "lithub-mirror",
                                    "owner": { "login": "xihale" },
                                    "description": "Issues off",
                                    "isPrivate": false,
                                    "isArchived": false,
                                    "hasIssuesEnabled": false,
                                    "viewerPermission": "ADMIN"
                                  },
                                  {
                                    "id": "R_read",
                                    "name": "lithub-readonly",
                                    "owner": { "login": "xihale" },
                                    "description": "Read only",
                                    "isPrivate": false,
                                    "isArchived": false,
                                    "hasIssuesEnabled": true,
                                    "viewerPermission": "READ"
                                  }
                                ]
                              }
                            }
                          }
                        }
                        """.trimIndent(),
                    )
                }
            val repository = createRepository(api)

            val result = repository.getTransferableRepos(owner = "xihale", currentRepo = "lithub")

            assertTrue(result.isSuccess)
            assertEquals(
                listOf(
                    TransferableRepo(
                        id = "R_core",
                        owner = "xihale",
                        name = "lithub-core",
                        description = "Shared sync engine",
                        isPrivate = false,
                    ),
                ),
                result.getOrNull(),
            )
        }

    @Test
    fun transferIssue_sendsVariablesAndParsesNewCoordinates() =
        runBlocking {
            var capturedRequest: GraphQlRequestDto? = null
            val api =
                fakeApi { method, args ->
                    assertEquals("executeGraphQl", method)
                    capturedRequest = args?.get(0) as GraphQlRequestDto
                    parseJson(
                        """
                        {
                          "data": {
                            "transferIssue": {
                              "issue": {
                                "number": 88,
                                "repository": {
                                  "name": "lithub-core",
                                  "owner": {
                                    "login": "xihale"
                                  }
                                }
                              }
                            }
                          }
                        }
                        """.trimIndent(),
                    )
                }
            val repository = createRepository(api)

            val result =
                repository.transferIssue(
                    owner = "xihale",
                    repo = "lithub",
                    number = 412,
                    issueNodeId = "I_412",
                    targetRepositoryId = "R_core",
                    createLabelsIfMissing = false,
                )

            assertTrue(result.isSuccess)
            assertEquals(
                TransferredIssue(owner = "xihale", repo = "lithub-core", number = 88),
                result.getOrNull(),
            )
            val vars = checkNotNull(capturedRequest?.variables)
            assertEquals("I_412", vars["issueId"]?.jsonPrimitive?.content)
            assertEquals("R_core", vars["repositoryId"]?.jsonPrimitive?.content)
            assertFalse(vars["createLabelsIfMissing"]?.jsonPrimitive?.booleanOrNull ?: true)
        }

    private fun parseJson(raw: String): JsonObject = Json.parseToJsonElement(raw) as JsonObject

    private fun createRepository(
        api: GitHubApiService,
        token: String? = "test-token",
    ): DefaultLitHubRepository =
        DefaultLitHubRepository(
            repoDao = noopProxy(),
            notificationDao = noopProxy(),
            preferences = FakePreferences(token),
            apiService = api,
            clearDatabaseTables = {},
        )

    private fun fakeApi(handler: (method: String, args: Array<Any?>?) -> Any?): GitHubApiService =
        Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, args ->
            handler(method.name, args)
        } as GitHubApiService

    private inline fun <reified T> noopProxy(): T =
        Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java),
        ) { _, method, _ ->
            throw UnsupportedOperationException("Unexpected call: ${method.name}")
        } as T

    private class FakePreferences(
        private val token: String?,
    ) : UserPreferencesStore by unimplementedPreferences() {
        override val cachedUserFlow: Flow<GitHubUser?> =
            MutableStateFlow(GitHubUser(login = "xihale", name = "xihale", avatarUrl = ""))

        override suspend fun getAccessToken(): String? = token
    }

    companion object {
        private fun unimplementedPreferences(): UserPreferencesStore =
            Proxy.newProxyInstance(
                UserPreferencesStore::class.java.classLoader,
                arrayOf(UserPreferencesStore::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected preferences call: ${method.name}")
            } as UserPreferencesStore
    }
}
