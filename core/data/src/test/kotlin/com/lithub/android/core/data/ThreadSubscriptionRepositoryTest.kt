package com.lithub.android.core.data

import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.ThreadSubscriptionState
import com.lithub.android.core.model.ThreadSubscriptionStatus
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class ThreadSubscriptionRepositoryTest {
    @Test
    fun getThreadSubscription_parsesIssueStatesAndViewerCanSubscribe() =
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
                            "repository": {
                              "issue": {
                                "viewerSubscription": "SUBSCRIBED",
                                "viewerCanSubscribe": true
                              }
                            }
                          }
                        }
                        """.trimIndent(),
                    )
                }
            val repository = createRepository(api)

            val result = repository.getThreadSubscription("xihale", "lithub", 248, isPullRequest = false)

            assertTrue(result.isSuccess)
            assertEquals(
                ThreadSubscriptionStatus(state = ThreadSubscriptionState.SUBSCRIBED, viewerCanSubscribe = true),
                result.getOrNull(),
            )
            val req = checkNotNull(capturedRequest)
            assertTrue(req.query.contains("issue(number:"))
            assertEquals(
                "xihale",
                req.variables
                    ?.get("owner")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(
                "lithub",
                req.variables
                    ?.get("repo")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(
                "248",
                req.variables
                    ?.get("number")
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun getThreadSubscription_parsesPullRequestIgnoredAndDisabledViewerCanSubscribe() =
        runBlocking {
            var capturedRequest: GraphQlRequestDto? = null
            val api =
                fakeApi { _, args ->
                    capturedRequest = args?.get(0) as GraphQlRequestDto
                    parseJson(
                        """
                        {
                          "data": {
                            "repository": {
                              "pullRequest": {
                                "viewerSubscription": "IGNORED",
                                "viewerCanSubscribe": false
                              }
                            }
                          }
                        }
                        """.trimIndent(),
                    )
                }
            val repository = createRepository(api)

            val result = repository.getThreadSubscription("xihale", "lithub", 99, isPullRequest = true)

            assertTrue(result.isSuccess)
            assertEquals(
                ThreadSubscriptionStatus(state = ThreadSubscriptionState.IGNORED, viewerCanSubscribe = false),
                result.getOrNull(),
            )
            assertTrue(capturedRequest!!.query.contains("pullRequest(number:"))
        }

    @Test
    fun getThreadSubscription_failsWhenSignedOutOrGraphQlReturnsError() =
        runBlocking {
            val signedOutRepo =
                createRepository(
                    api = fakeApi { _, _ -> error("Should not call API when signed out") },
                    token = null,
                )
            assertTrue(signedOutRepo.getThreadSubscription("xihale", "lithub", 1, isPullRequest = false).isFailure)

            val errorApi =
                fakeApi { _, _ ->
                    parseJson("""{ "errors": [{ "message": "Forbidden", "type": "FORBIDDEN" }] }""")
                }
            val errorRepo = createRepository(errorApi)
            assertTrue(errorRepo.getThreadSubscription("xihale", "lithub", 1, isPullRequest = true).isFailure)
        }

    @Test
    fun updateThreadSubscription_sendsMutationVariablesAndParsesUpdatedState() =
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
                            "updateSubscription": {
                              "subscribable": {
                                "viewerSubscription": "UNSUBSCRIBED"
                              }
                            }
                          }
                        }
                        """.trimIndent(),
                    )
                }
            val repository = createRepository(api)

            val result = repository.updateThreadSubscription("I_kwDO1234", ThreadSubscriptionState.UNSUBSCRIBED)

            assertTrue(result.isSuccess)
            assertEquals(ThreadSubscriptionState.UNSUBSCRIBED, result.getOrNull())
            val req = checkNotNull(capturedRequest)
            assertTrue(req.query.contains("updateSubscription("))
            assertEquals(
                "I_kwDO1234",
                req.variables
                    ?.get("subscribableId")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(
                "UNSUBSCRIBED",
                req.variables
                    ?.get("state")
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun updateThreadSubscription_rejectsBlankNodeIdAndSignedOutViewer() =
        runBlocking {
            val repo = createRepository(fakeApi { _, _ -> error("Unexpected API call") })
            assertFalse(repo.updateThreadSubscription("   ", ThreadSubscriptionState.SUBSCRIBED).isSuccess)

            val signedOutRepo =
                createRepository(
                    api = fakeApi { _, _ -> error("Unexpected API call") },
                    token = null,
                )
            assertFalse(
                signedOutRepo
                    .updateThreadSubscription("I_kwDO1234", ThreadSubscriptionState.SUBSCRIBED)
                    .isSuccess,
            )
        }

    @Test
    fun getPullRequestDetailExtras_combinesQueryCachesWithinTtlAndRespectsForceRefreshAndMutation() =
        runBlocking {
            val queries = mutableListOf<String>()
            var subscriptionState = "SUBSCRIBED"
            var pendingBody = "Initial draft"
            val api =
                fakeApi { method, args ->
                    assertEquals("executeGraphQl", method)
                    val req = args?.get(0) as GraphQlRequestDto
                    queries += req.query
                    if (req.query.contains("updateSubscription(")) {
                        subscriptionState = "UNSUBSCRIBED"
                        parseJson(updateSubUnsubscribedJson)
                    } else {
                        parseJson(prDetailExtrasJson(subscriptionState, pendingBody))
                    }
                }
            val repository = createRepository(api)

            val first = repository.getPullRequestDetailExtras("xihale", "lithub", 42).getOrThrow()
            assertEquals(1, queries.size)
            assertTrue(queries[0].contains("viewerSubscription"))
            assertTrue(queries[0].contains("states: [PENDING]"))
            assertFalse(queries[0].contains("reviewThreads"))
            assertEquals(ThreadSubscriptionState.SUBSCRIBED, first.subscription?.state)
            assertEquals("PRR_42", first.pendingReview?.reviewId)

            val second = repository.getPullRequestDetailExtras("xihale", "lithub", 42).getOrThrow()
            assertEquals(first, second)
            assertEquals(
                first.subscription,
                repository.getThreadSubscription("xihale", "lithub", 42, isPullRequest = true).getOrThrow(),
            )
            assertEquals(
                first.pendingReview,
                repository.getPendingPullRequestReview("xihale", "lithub", 42).getOrThrow(),
            )
            assertEquals(1, queries.size)

            pendingBody = "Updated draft"
            val refreshed =
                repository.withForceRefresh {
                    repository.getPullRequestDetailExtras("xihale", "lithub", 42).getOrThrow()
                }
            assertEquals(2, queries.size)
            assertEquals("Updated draft", refreshed.pendingReview?.body)

            assertEquals(
                ThreadSubscriptionState.UNSUBSCRIBED,
                repository.updateThreadSubscription("PR_kwDO42", ThreadSubscriptionState.UNSUBSCRIBED).getOrThrow(),
            )
            val afterMutation =
                repository.getThreadSubscription("xihale", "lithub", 42, isPullRequest = true).getOrThrow()
            assertEquals(4, queries.size)
            assertEquals(ThreadSubscriptionState.UNSUBSCRIBED, afterMutation.state)
        }

    private fun prDetailExtrasJson(
        subscriptionState: String,
        pendingBody: String,
    ): String =
        """
        {
          "data": {
            "repository": {
              "pullRequest": {
                "viewerSubscription": "$subscriptionState",
                "viewerCanSubscribe": true,
                "reviews": {
                  "nodes": [
                    {
                      "id": "PRR_42",
                      "databaseId": 420,
                      "body": "$pendingBody",
                      "state": "PENDING",
                      "viewerDidAuthor": true,
                      "author": { "login": "octocat" },
                      "comments": { "totalCount": 1 }
                    }
                  ]
                }
              }
            }
          }
        }
        """.trimIndent()

    private val updateSubUnsubscribedJson =
        """{"data":{"updateSubscription":{"subscribable":{"viewerSubscription":"UNSUBSCRIBED"}}}}"""

    @Test
    fun getPullRequestDetailExtras_skipsNetworkWhenSignedOut() =
        runBlocking {
            val signedOutRepo =
                createRepository(
                    api = fakeApi { _, _ -> error("Should not call API when signed out") },
                    token = null,
                )
            val result = signedOutRepo.getPullRequestDetailExtras("xihale", "lithub", 42).getOrThrow()
            assertEquals(null, result.subscription)
            assertEquals(null, result.pendingReview)
        }

    private fun createRepository(
        api: GitHubApiService,
        token: String? = "ghp_test_token",
    ): DefaultLitHubRepository =
        DefaultLitHubRepository(
            repoDao = noopProxy(),
            notificationDao = noopProxy(),
            preferences = FakeSubscriptionPreferences(token),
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

    private class FakeSubscriptionPreferences(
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
