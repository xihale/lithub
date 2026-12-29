package com.lithub.android.core.data

import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PrState
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GraphQlRequestDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class IssueAndPrRelationshipsRepositoryTest {
    @Test
    fun getIssueRelationships_parsesParentSubIssuesSummaryAndLinkedPrs() =
        runBlocking {
            var capturedRequest: GraphQlRequestDto? = null
            val api =
                fakeApi { method, args ->
                    assertEquals("executeGraphQl", method)
                    capturedRequest = args?.get(0) as GraphQlRequestDto
                    parseJson(ISSUE_RELATIONSHIPS_JSON)
                }
            val repository = createRepository(api)

            val result = repository.getIssueRelationships("xihale", "lithub", 418, first = 3)

            assertTrue(result.isSuccess)
            val rel = checkNotNull(result.getOrNull())
            assertEquals("xihale/lithub", rel.parent?.repoFullName)
            assertEquals(412, rel.parent?.number)
            assertEquals("Mobile parity roadmap", rel.parent?.title)

            assertEquals(5, rel.subIssuesSummary.total)
            assertEquals(3, rel.subIssuesSummary.completed)
            assertEquals(60, rel.subIssuesSummary.percentCompleted)
            assertEquals(2, rel.subIssues.size)
            assertEquals(419, rel.subIssues[0].number)
            assertTrue(rel.subIssues[0].isClosed)
            assertEquals("COMPLETED", rel.subIssues[0].stateReason)
            assertEquals("other/repo", rel.subIssues[1].repoFullName)
            assertEquals(420, rel.subIssues[1].number)
            assertFalse(rel.subIssues[1].isClosed)
            assertTrue(rel.subIssuesHasNextPage)
            assertEquals("cursor_1", rel.subIssuesEndCursor)

            assertEquals(3, rel.linkedPullRequests.size)
            assertEquals(PrState.OPEN, rel.linkedPullRequests[0].state)
            assertEquals(PrState.MERGED, rel.linkedPullRequests[1].state)
            assertEquals("other/repo", rel.linkedPullRequests[1].repoFullName)
            assertEquals(PrState.DRAFT, rel.linkedPullRequests[2].state)
            assertTrue(rel.linkedPullRequests[2].isDraft)

            val req = checkNotNull(capturedRequest)
            assertTrue(req.query.contains("closedByPullRequestsReferences"))
            assertEquals(
                "3",
                req.variables
                    ?.get("subIssuesFirst")
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun getIssueRelationships_cachesResultAndForceRefreshBypassesCache() =
        runBlocking {
            var calls = 0
            val api =
                fakeApi { _, _ ->
                    calls++
                    parseJson(ISSUE_RELATIONSHIPS_JSON)
                }
            val repository = createRepository(api)

            assertTrue(repository.getIssueRelationships("xihale", "lithub", 418).isSuccess)
            assertTrue(repository.getIssueRelationships("xihale", "lithub", 418).isSuccess)
            assertEquals(1, calls)

            val refreshed =
                repository.withForceRefresh {
                    repository.getIssueRelationships("xihale", "lithub", 418)
                }
            assertTrue(refreshed.isSuccess)
            assertEquals(2, calls)
        }

    @Test
    fun getMoreIssueSubIssues_mergesIntoCachedRelationships() =
        runBlocking {
            var callCount = 0
            val api =
                fakeApi { _, _ ->
                    callCount++
                    if (callCount == 1) {
                        parseJson(ISSUE_RELATIONSHIPS_JSON)
                    } else {
                        parseJson(
                            """
                            {
                              "data": {
                                "repository": {
                                  "issue": {
                                    "subIssues": {
                                      "pageInfo": {
                                        "hasNextPage": false,
                                        "endCursor": null
                                      },
                                      "nodes": [
                                        {
                                          "number": 421,
                                          "title": "Wire native issue navigation",
                                          "state": "OPEN",
                                          "stateReason": null,
                                          "repository": { "nameWithOwner": "xihale/lithub" }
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
                }
            val repository = createRepository(api)

            val initial = repository.getIssueRelationships("xihale", "lithub", 418).getOrThrow()
            assertEquals(2, initial.subIssues.size)

            val page = repository.getMoreIssueSubIssues("xihale", "lithub", 418, after = "cursor_1").getOrThrow()
            assertEquals(1, page.items.size)
            assertEquals(421, page.items[0].number)
            assertFalse(page.hasNextPage)

            val cachedAfter = repository.getIssueRelationships("xihale", "lithub", 418).getOrThrow()
            assertEquals(2, callCount)
            assertEquals(3, cachedAfter.subIssues.size)
            assertFalse(cachedAfter.subIssuesHasNextPage)
        }

    @Test
    fun getPullRequestRelationships_parsesClosingIssuesAndCaches() =
        runBlocking {
            var calls = 0
            val api =
                fakeApi { _, _ ->
                    calls++
                    parseJson(
                        """
                        {
                          "data": {
                            "repository": {
                              "pullRequest": {
                                "closingIssuesReferences": {
                                  "nodes": [
                                    {
                                      "number": 418,
                                      "title": "Support GraphQL relationship queries",
                                      "state": "OPEN",
                                      "stateReason": null,
                                      "repository": { "nameWithOwner": "xihale/lithub" }
                                    },
                                    {
                                      "number": 12,
                                      "title": "Cross-repo requirement",
                                      "state": "CLOSED",
                                      "stateReason": "NOT_PLANNED",
                                      "repository": { "nameWithOwner": "acme/core" }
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

            val first = repository.getPullRequestRelationships("xihale", "lithub", 425).getOrThrow()
            val second = repository.getPullRequestRelationships("xihale", "lithub", 425).getOrThrow()

            assertEquals(1, calls)
            assertEquals(first, second)
            assertEquals(2, first.closingIssues.size)
            assertEquals("xihale/lithub", first.closingIssues[0].repoFullName)
            assertFalse(first.closingIssues[0].isClosed)
            assertEquals("acme/core", first.closingIssues[1].repoFullName)
            assertTrue(first.closingIssues[1].isClosed)
            assertEquals("NOT_PLANNED", first.closingIssues[1].stateReason)
        }

    @Test
    fun relationshipsQueries_skipNetworkWhenSignedOutAndPropagateGraphQlErrors() =
        runBlocking {
            val signedOutRepo =
                createRepository(
                    api = fakeApi { _, _ -> error("Should not call API when signed out") },
                    token = null,
                )
            assertTrue(signedOutRepo.getIssueRelationships("xihale", "lithub", 418).getOrThrow().isEmpty)
            assertTrue(signedOutRepo.getPullRequestRelationships("xihale", "lithub", 425).getOrThrow().isEmpty)

            val errorRepo =
                createRepository(
                    api =
                        fakeApi { _, _ ->
                            parseJson("""{ "errors": [{ "message": "Forbidden", "type": "FORBIDDEN" }] }""")
                        },
                )
            assertNotNull(errorRepo.getIssueRelationships("xihale", "lithub", 418).exceptionOrNull())
            assertNotNull(errorRepo.getPullRequestRelationships("xihale", "lithub", 425).exceptionOrNull())
        }

    private fun createRepository(
        api: GitHubApiService,
        token: String? = "ghp_test_token",
    ): DefaultLitHubRepository =
        DefaultLitHubRepository(
            repoDao = noopProxy(),
            notificationDao = noopProxy(),
            preferences = FakeRelationshipsPreferences(token),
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

    private class FakeRelationshipsPreferences(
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
        private val ISSUE_RELATIONSHIPS_JSON =
            """
            {
              "data": {
                "repository": {
                  "issue": {
                    "parent": {
                      "number": 412,
                      "title": "Mobile parity roadmap",
                      "state": "OPEN",
                      "stateReason": null,
                      "repository": { "nameWithOwner": "xihale/lithub" }
                    },
                    "subIssuesSummary": {
                      "total": 5,
                      "completed": 3,
                      "percentCompleted": 60
                    },
                    "subIssues": {
                      "pageInfo": {
                        "hasNextPage": true,
                        "endCursor": "cursor_1"
                      },
                      "nodes": [
                        {
                          "number": 419,
                          "title": "Parse parent and sub-issue fields",
                          "state": "CLOSED",
                          "stateReason": "COMPLETED",
                          "repository": { "nameWithOwner": "xihale/lithub" }
                        },
                        {
                          "number": 420,
                          "title": "Add collapsible Sub-issues section",
                          "state": "OPEN",
                          "stateReason": null,
                          "repository": { "nameWithOwner": "other/repo" }
                        }
                      ]
                    },
                    "closedByPullRequestsReferences": {
                      "nodes": [
                        {
                          "number": 425,
                          "title": "feat: load issue links via GraphQL",
                          "state": "OPEN",
                          "isDraft": false,
                          "repository": { "nameWithOwner": "xihale/lithub" }
                        },
                        {
                          "number": 428,
                          "title": "ui: add Development rows on PR detail",
                          "state": "MERGED",
                          "isDraft": false,
                          "repository": { "nameWithOwner": "other/repo" }
                        },
                        {
                          "number": 429,
                          "title": "wip: draft pr",
                          "state": "OPEN",
                          "isDraft": true,
                          "repository": { "nameWithOwner": "xihale/lithub" }
                        }
                      ]
                    }
                  }
                }
              }
            }
            """.trimIndent()

        private fun unimplementedPreferences(): UserPreferencesStore =
            Proxy.newProxyInstance(
                UserPreferencesStore::class.java.classLoader,
                arrayOf(UserPreferencesStore::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected preferences call: ${method.name}")
            } as UserPreferencesStore
    }
}
