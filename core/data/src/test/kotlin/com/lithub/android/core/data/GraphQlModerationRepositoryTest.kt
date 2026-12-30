package com.lithub.android.core.data

import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CommentModerationState
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GraphQlRequestDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class GraphQlModerationRepositoryTest {
    @Test
    fun getCommentModerationStates_batchesNodeIdsAndParsesMinimizableFields() =
        runBlocking {
            val capturedRequests = mutableListOf<GraphQlRequestDto>()
            val api =
                fakeApi { method, args ->
                    assertEquals("executeGraphQl", method)
                    val request = args?.get(0) as GraphQlRequestDto
                    capturedRequests += request
                    val ids =
                        request.variables
                            ?.get("ids")
                            ?.jsonArray
                            .orEmpty()
                            .map { it.jsonPrimitive.content }
                    val nodesJson =
                        ids.joinToString(",") { id ->
                            """
                            {
                              "id": "$id",
                              "isMinimized": ${id == "IC_2"},
                              "minimizedReason": ${if (id == "IC_2") "\"SPAM\"" else "null"},
                              "viewerCanMinimize": ${id != "IC_2"},
                              "viewerCanUnminimize": ${id == "IC_2"}
                            }
                            """.trimIndent()
                        }
                    parseJson("""{"data":{"nodes":[$nodesJson]}}""")
                }
            val repository = createRepository(api)
            val inputIds = (1..105).map { "IC_$it" } + listOf("IC_1", "  ", "")

            val states = repository.getCommentModerationStates(inputIds).getOrThrow()

            assertEquals(2, capturedRequests.size)
            assertEquals(
                100,
                capturedRequests[0]
                    .variables
                    ?.get("ids")
                    ?.jsonArray
                    ?.size,
            )
            assertEquals(
                5,
                capturedRequests[1]
                    .variables
                    ?.get("ids")
                    ?.jsonArray
                    ?.size,
            )
            assertEquals(105, states.size)
            assertEquals(
                CommentModerationState(
                    nodeId = "IC_2",
                    isMinimized = true,
                    minimizedReason = "SPAM",
                    viewerCanMinimize = false,
                    viewerCanUnminimize = true,
                ),
                states["IC_2"],
            )
            assertTrue(states["IC_1"]?.viewerCanMinimize == true)
        }

    @Test
    fun getCommentModerationStates_skipsNetworkWhenEmptyOrSignedOut() =
        runBlocking {
            val signedOutRepo =
                createRepository(
                    api = fakeApi { _, _ -> error("Should not call API when signed out") },
                    token = null,
                )
            assertEquals(
                emptyMap<String, CommentModerationState>(),
                signedOutRepo.getCommentModerationStates(listOf("IC_1")).getOrThrow(),
            )

            val signedInRepo = createRepository(api = fakeApi { _, _ -> error("Should not call API for blank IDs") })
            assertEquals(
                emptyMap<String, CommentModerationState>(),
                signedInRepo.getCommentModerationStates(listOf("", " ")).getOrThrow(),
            )
        }

    @Test
    fun minimizeAndUnminimizeComment_sendExpectedMutationsAndParseResponse() =
        runBlocking {
            val capturedRequests = mutableListOf<GraphQlRequestDto>()
            val api =
                fakeApi { _, args ->
                    val request = args?.get(0) as GraphQlRequestDto
                    capturedRequests += request
                    if (request.query.contains("unminimizeComment(")) {
                        parseJson(
                            """
                            {
                              "data": {
                                "unminimizeComment": {
                                  "unminimizedComment": {
                                    "isMinimized": false,
                                    "minimizedReason": null,
                                    "viewerCanMinimize": true,
                                    "viewerCanUnminimize": false
                                  }
                                }
                              }
                            }
                            """.trimIndent(),
                        )
                    } else {
                        parseJson(
                            """
                            {
                              "data": {
                                "minimizeComment": {
                                  "minimizedComment": {
                                    "isMinimized": true,
                                    "minimizedReason": "OFF_TOPIC",
                                    "viewerCanMinimize": false,
                                    "viewerCanUnminimize": true
                                  }
                                }
                              }
                            }
                            """.trimIndent(),
                        )
                    }
                }
            val repository = createRepository(api)

            val minimized = repository.minimizeComment("IC_42", "off_topic").getOrThrow()
            assertTrue(minimized.isMinimized)
            assertEquals("OFF_TOPIC", minimized.minimizedReason)
            assertTrue(minimized.viewerCanUnminimize)
            assertEquals(
                "IC_42",
                capturedRequests[0]
                    .variables
                    ?.get("subjectId")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(
                "OFF_TOPIC",
                capturedRequests[0]
                    .variables
                    ?.get("classifier")
                    ?.jsonPrimitive
                    ?.content,
            )

            val unminimized = repository.unminimizeComment("IC_42").getOrThrow()
            assertFalse(unminimized.isMinimized)
            assertTrue(unminimized.viewerCanMinimize)
            assertEquals(
                "IC_42",
                capturedRequests[1]
                    .variables
                    ?.get("subjectId")
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun dismissPullRequestReview_validatesInputsAndSendsMutation() =
        runBlocking {
            var capturedRequest: GraphQlRequestDto? = null
            val api =
                fakeApi { _, args ->
                    capturedRequest = args?.get(0) as GraphQlRequestDto
                    parseJson(
                        """{"data":{"dismissPullRequestReview":""" +
                            """{"pullRequestReview":{"id":"PRR_1","state":"DISMISSED"}}}}""",
                    )
                }
            val repository = createRepository(api)

            assertTrue(repository.dismissPullRequestReview("PRR_1", "   ").isFailure)
            assertTrue(repository.dismissPullRequestReview("  ", "Outdated").isFailure)

            val result = repository.dismissPullRequestReview("PRR_1", "Superseded by new commits")
            assertTrue(result.isSuccess)
            val req = checkNotNull(capturedRequest)
            assertTrue(req.query.contains("dismissPullRequestReview("))
            assertEquals(
                "PRR_1",
                req.variables
                    ?.get("pullRequestReviewId")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(
                "Superseded by new commits",
                req.variables
                    ?.get("message")
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun reviewThreadQuery_selectsAndParsesMinimizableFields() =
        runBlocking {
            var capturedQuery: String? = null
            val api =
                fakeApi { _, args ->
                    val request = args?.get(0) as GraphQlRequestDto
                    capturedQuery = request.query
                    parseJson(
                        """
                        {
                          "data": {
                            "repository": {
                              "pullRequest": {
                                "reviewThreads": {
                                  "nodes": [
                                    {
                                      "id": "PRRT_1",
                                      "isResolved": false,
                                      "isOutdated": false,
                                      "path": "Main.kt",
                                      "line": 12,
                                      "diffSide": "RIGHT",
                                      "comments": {
                                        "nodes": [
                                          {
                                            "id": "PRRC_7",
                                            "databaseId": 700,
                                            "body": "Nit",
                                            "createdAt": "2026-04-01T10:00:00Z",
                                            "author": { "login": "octocat" },
                                            "isMinimized": true,
                                            "minimizedReason": "RESOLVED",
                                            "viewerCanMinimize": false,
                                            "viewerCanUnminimize": true
                                          }
                                        ]
                                      }
                                    }
                                  ]
                                }
                              }
                            }
                          }
                        }
                        """.trimIndent(),
                    )
                }
            val repository = createRepository(api)

            val threads = repository.getPullRequestReviewThreads("xihale", "lithub", 42).getOrThrow()
            val comment = threads.single().comments.single()
            assertTrue(capturedQuery.orEmpty().contains("viewerCanMinimize"))
            assertTrue(capturedQuery.orEmpty().contains("viewerCanUnminimize"))
            assertEquals("PRRC_7", comment.nodeId)
            assertTrue(comment.isMinimized)
            assertEquals("RESOLVED", comment.minimizedReason)
            assertTrue(comment.viewerCanUnminimize)
        }

    private fun createRepository(
        api: GitHubApiService,
        token: String? = "ghp_test_token",
    ): DefaultLitHubRepository =
        DefaultLitHubRepository(
            repoDao = noopProxy(),
            notificationDao = noopProxy(),
            preferences = FakeModerationPreferences(token),
            apiService = api,
            clearDatabaseTables = {},
        )

    private fun fakeApi(handler: (methodName: String, args: Array<Any?>?) -> Any?): GitHubApiService =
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

    private fun parseJson(raw: String): JsonObject = Json.decodeFromString(JsonObject.serializer(), raw)

    private class FakeModerationPreferences(
        private val token: String?,
    ) : UserPreferencesStore by unimplementedPreferences() {
        override val cachedUserFlow: Flow<GitHubUser?> =
            MutableStateFlow(
                token?.let {
                    GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "")
                },
            )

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
