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
import com.lithub.android.core.network.GitHubPullRequestDto
import com.lithub.android.core.network.GraphQlRequestDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class PendingReviewLifecycleTest {
    private class InMemoryRepoDao : RepoDao {
        private val state = MutableStateFlow<List<RepoEntity>>(emptyList())

        override fun observeAll(): Flow<List<RepoEntity>> = state

        override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> = MutableStateFlow(emptyList())

        override fun observeCount(): Flow<Int> = MutableStateFlow(0)

        override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> = MutableStateFlow(emptyList())

        override fun observeByFullName(
            owner: String,
            name: String,
        ): Flow<RepoEntity?> = MutableStateFlow(null)

        override suspend fun getAllOnce(): List<RepoEntity> = state.value

        override suspend fun getByFullName(
            owner: String,
            name: String,
        ): RepoEntity? = null

        override suspend fun upsertAll(repos: List<RepoEntity>) {
            state.value = repos
        }

        override suspend fun toggleStar(repoId: String) = Unit

        override suspend fun clearAllPinned() {
            state.value = state.value.map { if (it.isPinned) it.copy(isPinned = false) else it }
        }

        override suspend fun unpinNotIn(pinnedIds: List<String>) {
            val pinnedSet = pinnedIds.toSet()
            state.value = state.value.map { if (it.isPinned && it.id !in pinnedSet) it.copy(isPinned = false) else it }
        }

        override suspend fun pinIds(pinnedIds: List<String>) {
            val pinnedSet = pinnedIds.toSet()
            state.value = state.value.map { if (!it.isPinned && it.id in pinnedSet) it.copy(isPinned = true) else it }
        }

        override suspend fun count(): Int = state.value.size

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class InMemoryNotificationDao : NotificationDao {
        private val state = MutableStateFlow<List<NotificationEntity>>(emptyList())

        override fun observeAll(): Flow<List<NotificationEntity>> = state

        override fun observeUnreadCount(): Flow<Int> = MutableStateFlow(0)

        override suspend fun getAllOnce(): List<NotificationEntity> = state.value

        override suspend fun getFlagsByIds(ids: List<String>): List<NotificationFlagProjection> {
            val idSet = ids.toSet()
            return state.value
                .filter { it.id in idSet }
                .map { NotificationFlagProjection(id = it.id, isSaved = it.isSaved, isDone = it.isDone) }
        }

        override suspend fun upsertAll(notifications: List<NotificationEntity>) {
            state.value = notifications
        }

        override suspend fun unmarkDone(id: String) = Unit

        override suspend fun markDoneIds(ids: List<String>) = Unit

        override suspend fun toggleSaved(id: String) = Unit

        override suspend fun toggleSavedIds(ids: List<String>) = Unit

        override suspend fun markRead(id: String) = Unit

        override suspend fun markReadIds(ids: List<String>) = Unit

        override suspend fun markUnread(id: String) = Unit

        override suspend fun markUnreadIds(ids: List<String>) = Unit

        override suspend fun markAllRead() = Unit

        override suspend fun count(): Int = state.value.size

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class FakePreferences(
        var token: String? = "ghp_test",
        userLogin: String? = "reviewer1",
    ) : UserPreferencesStore {
        override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
        override val cachedUserFlow: Flow<GitHubUser?> =
            MutableStateFlow(
                userLogin?.let {
                    GitHubUser(
                        login = it,
                        name = it,
                        avatarUrl = "",
                        bio = "",
                        publicRepos = 0,
                        followers = 0,
                    )
                },
            )
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)

        override suspend fun setThemeMode(mode: ThemeMode) = Unit

        override suspend fun setCodeTheme(theme: CodeTheme) = Unit

        override suspend fun getAccessToken(): String? = token

        override suspend fun setAccessToken(token: String?) {
            this.token = token
        }

        override suspend fun setOAuthClientId(clientId: String?) = Unit

        override suspend fun setCachedUser(user: GitHubUser?) = Unit

        override suspend fun getPendingPkceSession(): PendingPkceSession? = null

        override suspend fun setPendingPkceSession(session: PendingPkceSession?) = Unit

        override suspend fun clearAuthSession() {
            token = null
        }
    }

    private fun fakeApi(handler: (methodName: String, args: Array<Any?>?) -> Any?): GitHubApiService =
        Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, args ->
            handler(method.name, args)
        } as GitHubApiService

    private fun repo(
        api: GitHubApiService,
        prefs: FakePreferences = FakePreferences(),
    ): DefaultLitHubRepository =
        DefaultLitHubRepository(
            repoDao = InMemoryRepoDao(),
            notificationDao = InMemoryNotificationDao(),
            preferences = prefs,
            apiService = api,
            clearDatabaseTables = {},
        )

    private fun parseJson(raw: String): JsonObject = Json.decodeFromString(JsonObject.serializer(), raw)

    @Test
    fun getPendingPullRequestReview_returnsViewerPendingReviewAndUpdatesObservedFlow() =
        runBlocking {
            val api =
                fakeApi { method, _ ->
                    assertEquals("executeGraphQl", method)
                    parseJson(
                        """
                        {
                          "data": {
                            "repository": {
                              "pullRequest": {
                                "reviews": {
                                  "nodes": [
                                    {
                                      "id": "PRR_other",
                                      "databaseId": 100,
                                      "body": "Other user draft",
                                      "state": "PENDING",
                                      "viewerDidAuthor": false,
                                      "author": { "login": "someone_else" },
                                      "comments": { "totalCount": 5 }
                                    },
                                    {
                                      "id": "PRR_mine",
                                      "databaseId": 200,
                                      "body": "My draft summary",
                                      "state": "PENDING",
                                      "viewerDidAuthor": true,
                                      "author": { "login": "reviewer1" },
                                      "comments": { "totalCount": 2 }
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
            val repository = repo(api)

            val result = repository.getPendingPullRequestReview("octocat", "hello-world", 42)
            assertTrue(result.isSuccess)
            val pending = result.getOrNull()
            assertNotNull(pending)
            assertEquals("PRR_mine", pending!!.reviewId)
            assertEquals(200L, pending.databaseId)
            assertEquals("My draft summary", pending.body)
            assertEquals(2, pending.commentCount)
            assertEquals(pending, repository.observePendingPullRequestReview("octocat/hello-world", 42).first())
        }

    @Test
    fun startPendingPullRequestReview_reusesExistingPendingReviewInsteadOfCreatingSecondOne() =
        runBlocking {
            var addReviewCalls = 0
            val api =
                fakeApi { method, args ->
                    assertEquals("executeGraphQl", method)
                    val req = args?.get(0) as GraphQlRequestDto
                    when {
                        req.query.contains("states: [PENDING]") ->
                            parseJson(
                                """
                                {
                                  "data": {
                                    "repository": {
                                      "pullRequest": {
                                        "reviews": {
                                          "nodes": [
                                            {
                                              "id": "PRR_existing",
                                              "databaseId": 301,
                                              "body": "",
                                              "state": "PENDING",
                                              "viewerDidAuthor": true,
                                              "author": { "login": "reviewer1" },
                                              "comments": { "totalCount": 1 }
                                            }
                                          ]
                                        }
                                      }
                                    }
                                  }
                                }
                                """.trimIndent(),
                            )
                        req.query.contains("addPullRequestReview(") -> {
                            addReviewCalls++
                            error("Should not create a second pending review")
                        }
                        else -> error("Unexpected GraphQL query: ${req.query}")
                    }
                }
            val repository = repo(api)

            val result = repository.startPendingPullRequestReview("octocat", "hello-world", 42)
            assertTrue(result.isSuccess)
            assertEquals("PRR_existing", result.getOrNull()?.reviewId)
            assertEquals(0, addReviewCalls)
        }

    @Test
    fun createPullRequestReviewThread_attachesToPendingReviewAndIncrementsCommentCount() =
        runBlocking {
            val capturedVars = mutableListOf<JsonObject?>()
            val api =
                fakeApi { method, args ->
                    if (method == "getPullRequest") {
                        return@fakeApi GitHubPullRequestDto(nodeId = "PR_node_42", number = 42)
                    }
                    assertEquals("executeGraphQl", method)
                    val req = args?.get(0) as GraphQlRequestDto
                    capturedVars += req.variables
                    when {
                        req.query.contains("states: [PENDING]") ->
                            parseJson(
                                """
                                {
                                  "data": {
                                    "repository": {
                                      "pullRequest": {
                                        "reviews": { "nodes": [] }
                                      }
                                    }
                                  }
                                }
                                """.trimIndent(),
                            )
                        req.query.contains("addPullRequestReview(") ->
                            parseJson(
                                """
                                {
                                  "data": {
                                    "addPullRequestReview": {
                                      "pullRequestReview": {
                                        "id": "PRR_new_1",
                                        "databaseId": 999,
                                        "body": "",
                                        "state": "PENDING",
                                        "author": { "login": "reviewer1" },
                                        "comments": { "totalCount": 0 }
                                      }
                                    }
                                  }
                                }
                                """.trimIndent(),
                            )
                        req.query.contains("addPullRequestReviewThread(") ->
                            parseJson(
                                """
                                {
                                  "data": {
                                    "addPullRequestReviewThread": {
                                      "thread": {
                                        "id": "PRRT_pending_1",
                                        "isResolved": false,
                                        "isOutdated": false,
                                        "path": "src/Main.kt",
                                        "line": 18,
                                        "diffSide": "RIGHT",
                                        "comments": {
                                          "nodes": [
                                            {
                                              "id": "PRRC_1",
                                              "databaseId": 5001,
                                              "body": "Use val here",
                                              "createdAt": "2026-01-01T00:00:00Z",
                                              "state": "PENDING",
                                              "pullRequestReview": { "id": "PRR_new_1", "state": "PENDING" },
                                              "author": { "login": "reviewer1", "avatarUrl": "" }
                                            }
                                          ]
                                        }
                                      }
                                    }
                                  }
                                }
                                """.trimIndent(),
                            )
                        else -> error("Unexpected GraphQL query: ${req.query}")
                    }
                }
            val repository = repo(api)

            val started = repository.startPendingPullRequestReview("octocat", "hello-world", 42).getOrThrow()
            assertEquals("PRR_new_1", started.reviewId)

            val thread =
                repository
                    .createPullRequestReviewThread(
                        owner = "octocat",
                        repo = "hello-world",
                        number = 42,
                        path = "src/Main.kt",
                        startLine = null,
                        line = 18,
                        side = "RIGHT",
                        body = "Use val here",
                        pullRequestReviewId = started.reviewId,
                    ).getOrThrow()

            assertTrue(thread.isPending)
            assertTrue(thread.comments.single().isPending)
            val threadVars = capturedVars.last()!!
            assertEquals("PRR_new_1", threadVars["pullRequestReviewId"]?.jsonPrimitive?.content)
            assertNull(threadVars["pullRequestId"])
            assertEquals(1, repository.observePendingPullRequestReview("octocat/hello-world", 42).first()?.commentCount)
        }

    @Test
    fun submitAndDeletePendingPullRequestReview_executeGraphQlMutationsAndClearPendingCache() =
        runBlocking {
            val queries = mutableListOf<String>()
            val variables = mutableListOf<JsonObject?>()
            val api =
                fakeApi { method, args ->
                    assertEquals("executeGraphQl", method)
                    val req = args?.get(0) as GraphQlRequestDto
                    queries += req.query
                    variables += req.variables
                    when {
                        req.query.contains("submitPullRequestReview(") ->
                            parseJson(
                                """
                                {
                                  "data": {
                                    "submitPullRequestReview": {
                                      "pullRequestReview": { "id": "PRR_1", "state": "APPROVED", "body": "Looks solid" }
                                    }
                                  }
                                }
                                """.trimIndent(),
                            )
                        req.query.contains("deletePullRequestReview(") ->
                            parseJson(
                                """
                                {
                                  "data": {
                                    "deletePullRequestReview": {
                                      "pullRequestReview": { "id": "PRR_2" }
                                    }
                                  }
                                }
                                """.trimIndent(),
                            )
                        else -> error("Unexpected query: ${req.query}")
                    }
                }
            val repository = repo(api)

            val submitResult =
                repository.submitPendingPullRequestReview(
                    repoFullName = "octocat/hello-world",
                    prNumber = 42,
                    pullRequestReviewId = "PRR_1",
                    event = "APPROVE",
                    body = "Looks solid",
                )
            assertTrue(submitResult.isSuccess)
            assertTrue(queries[0].contains("submitPullRequestReview"))
            assertEquals("PRR_1", variables[0]?.get("pullRequestReviewId")?.jsonPrimitive?.content)
            assertEquals("APPROVE", variables[0]?.get("event")?.jsonPrimitive?.content)
            assertEquals("Looks solid", variables[0]?.get("body")?.jsonPrimitive?.content)
            assertNull(repository.observePendingPullRequestReview("octocat/hello-world", 42).first())

            val deleteResult =
                repository.deletePendingPullRequestReview(
                    repoFullName = "octocat/hello-world",
                    prNumber = 42,
                    pullRequestReviewId = "PRR_2",
                )
            assertTrue(deleteResult.isSuccess)
            assertTrue(queries[1].contains("deletePullRequestReview"))
            assertEquals("PRR_2", variables[1]?.get("pullRequestReviewId")?.jsonPrimitive?.content)
            assertNull(repository.observePendingPullRequestReview("octocat/hello-world", 42).first())
        }

    @Test
    fun pendingReviewMutations_requireAuthenticatedSession() =
        runBlocking {
            val api = fakeApi { _, _ -> error("API should not be called when signed out") }
            val repository = repo(api, prefs = FakePreferences(token = null, userLogin = null))

            assertTrue(repository.getPendingPullRequestReview("octocat", "hello-world", 42).getOrNull() == null)
            assertTrue(repository.startPendingPullRequestReview("octocat", "hello-world", 42).isFailure)
            assertTrue(
                repository.submitPendingPullRequestReview("octocat/hello-world", 42, "PRR_1", "APPROVE", "").isFailure,
            )
            assertTrue(repository.deletePendingPullRequestReview("octocat/hello-world", 42, "PRR_1").isFailure)
            assertFalse(repository.startPendingPullRequestReview("octocat", "hello-world", 42).isSuccess)
        }

    @Test
    fun getPullRequestDiffReviewMetadata_combinesQueryCachesAndReusesPendingReviewFromPrDetail() =
        runBlocking {
            val queries = mutableListOf<String>()
            var threadResolved = false
            val api =
                fakeApi { method, args ->
                    assertEquals("executeGraphQl", method)
                    val req = args?.get(0) as GraphQlRequestDto
                    queries += req.query
                    parseJson(diffReviewMetadataJson(threadResolved))
                }

            val coldRepo = repo(api)
            val coldMeta = coldRepo.getPullRequestDiffReviewMetadata("octocat", "hello-world", 42).getOrThrow()
            assertEquals(1, queries.size)
            assertTrue(queries[0].contains("reviewThreads(first: 100)"))
            assertTrue(queries[0].contains("states: [PENDING]"))
            assertEquals("PRR_mine", coldMeta.pendingReview?.reviewId)
            assertEquals(
                coldMeta.pendingReview,
                coldRepo.observePendingPullRequestReview("octocat/hello-world", 42).first(),
            )

            assertEquals(coldMeta, coldRepo.getPullRequestDiffReviewMetadata("octocat", "hello-world", 42).getOrThrow())
            assertEquals(1, queries.size)

            threadResolved = true
            val refreshedMeta =
                coldRepo.withForceRefresh {
                    coldRepo.getPullRequestDiffReviewMetadata("octocat", "hello-world", 42).getOrThrow()
                }
            assertEquals(2, queries.size)
            assertTrue(refreshedMeta.reviewThreads.single().isResolved)

            queries.clear()
            val navRepo = repo(api)
            val detailExtras = navRepo.getPullRequestDetailExtras("octocat", "hello-world", 42).getOrThrow()
            assertEquals("PRR_mine", detailExtras.pendingReview?.reviewId)
            val diffFromDetail = navRepo.getPullRequestDiffReviewMetadata("octocat", "hello-world", 42).getOrThrow()
            assertEquals(2, queries.size)
            assertTrue(queries[1].contains("reviewThreads(first: 100)"))
            assertFalse(queries[1].contains("states: [PENDING]"))
            assertEquals("PRR_mine", diffFromDetail.pendingReview?.reviewId)

            queries.clear()
            val signedOutRepo = repo(api, prefs = FakePreferences(token = null, userLogin = null))
            val signedOutMeta =
                signedOutRepo
                    .getPullRequestDiffReviewMetadata(
                        "octocat",
                        "hello-world",
                        42,
                    ).getOrThrow()
            assertEquals(1, queries.size)
            assertFalse(queries[0].contains("states: [PENDING]"))
            assertNull(signedOutMeta.pendingReview)
        }

    @Test
    fun reviewAndThreadMutations_invalidateOrUpdateCachedEntries() =
        runBlocking {
            val tracker = MutationMockTracker()
            val api = fakeApi { method, args -> handleMutationMockCall(method, args, tracker, ::parseJson) }
            val repository = repo(api)

            suspend fun threads() = repository.getPullRequestReviewThreads("octocat", "hello-world", 42).getOrThrow()

            suspend fun pending() = repository.getPendingPullRequestReview("octocat", "hello-world", 42).getOrThrow()

            assertFalse(threads().single().isResolved)
            repository.resolveReviewThread("PRRT_1").getOrThrow()
            assertTrue(threads().single().isResolved)
            repository.unresolveReviewThread("PRRT_1").getOrThrow()
            assertFalse(threads().single().isResolved)
            assertEquals(3, tracker.threadFetches)

            val started = repository.startPendingPullRequestReview("octocat", "hello-world", 42).getOrThrow()
            assertEquals("PRR_started", started.reviewId)
            val fetchesAfterStart = tracker.pendingFetches
            assertEquals("PRR_started", pending()?.reviewId)
            assertEquals(fetchesAfterStart, tracker.pendingFetches)

            val created =
                repository
                    .createPullRequestReviewThread(
                        "octocat",
                        "hello-world",
                        42,
                        "src/App.kt",
                        null,
                        20,
                        body = "Inline",
                        pullRequestReviewId = "PRR_started",
                    ).getOrThrow()
            assertEquals("PRRT_new", created.threadId)
            assertEquals(1, pending()?.commentCount)
            assertEquals(1, threads().size)

            assertTrue(repository.replyToReviewThread("PRRT_1", "Reply").getOrThrow().isPending)
            assertEquals(1, threads().size)
            assertNull(pending())
            assertEquals(fetchesAfterStart + 1, tracker.pendingFetches)

            repository
                .submitPendingPullRequestReview(
                    "octocat/hello-world",
                    42,
                    "PRR_started",
                    "COMMENT",
                    "",
                ).getOrThrow()
            assertNull(pending())
            assertEquals(1, threads().size)

            repository.deletePendingPullRequestReview("octocat/hello-world", 42, "PRR_started").getOrThrow()
            assertNull(pending())
            assertEquals(1, threads().size)
            assertEquals(7, tracker.threadFetches)
        }
}

private class MutationMockTracker {
    var threadFetches: Int = 0
    var pendingFetches: Int = 0
    var resolvedFlag: Boolean = false
}

private fun handleMutationMockCall(
    method: String,
    args: Array<Any?>?,
    tracker: MutationMockTracker,
    parse: (String) -> Any,
): Any {
    if (method == "getPullRequest") {
        return GitHubPullRequestDto(id = 42L, nodeId = "PR_node_42", number = 42, title = "Test PR")
    }
    assertEquals("executeGraphQl", method)
    val query = (args?.get(0) as GraphQlRequestDto).query
    return parse(mutationResponseJson(query, tracker))
}

private fun mutationResponseJson(
    query: String,
    tracker: MutationMockTracker,
): String =
    when {
        query.contains("unresolveReviewThread(") -> {
            tracker.resolvedFlag = false
            """{"data":{"unresolveReviewThread":{"thread":{"id":"PRRT_1","isResolved":false}}}}"""
        }
        query.contains("resolveReviewThread(") -> {
            tracker.resolvedFlag = true
            """{"data":{"resolveReviewThread":{"thread":{"id":"PRRT_1","isResolved":true}}}}"""
        }
        query.contains("addPullRequestReviewThreadReply(") -> REPLY_THREAD_JSON
        query.contains("addPullRequestReviewThread(") -> ADD_THREAD_JSON
        query.contains("addPullRequestReview(") -> START_REVIEW_JSON
        query.contains("submitPullRequestReview(") -> SUBMIT_REVIEW_JSON
        query.contains("deletePullRequestReview(") -> DELETE_REVIEW_JSON
        query.contains("reviewThreads(first: 100)") -> {
            tracker.threadFetches++
            reviewThreadsOnlyJson(tracker.resolvedFlag)
        }
        query.contains("states: [PENDING]") -> {
            tracker.pendingFetches++
            """{"data":{"repository":{"pullRequest":{"reviews":{"nodes":[]}}}}}"""
        }
        else -> error("Unexpected query: $query")
    }

private fun diffReviewMetadataJson(threadResolved: Boolean): String =
    """
    {
      "data": {
        "repository": {
          "pullRequest": {
            "viewerSubscription": "SUBSCRIBED",
            "viewerCanSubscribe": true,
            "reviewThreads": {
              "nodes": [
                {
                  "id": "PRRT_1",
                  "isResolved": $threadResolved,
                  "isOutdated": false,
                  "path": "src/App.kt",
                  "line": 12,
                  "diffSide": "RIGHT",
                  "comments": { "nodes": [] }
                }
              ]
            },
            "reviews": {
              "nodes": [
                {
                  "id": "PRR_mine",
                  "databaseId": 200,
                  "body": "Draft body",
                  "state": "PENDING",
                  "viewerDidAuthor": true,
                  "author": { "login": "reviewer1" },
                  "comments": { "totalCount": 1 }
                }
              ]
            }
          }
        }
      }
    }
    """.trimIndent()

private fun reviewThreadsOnlyJson(resolvedFlag: Boolean): String =
    """
    {
      "data": {
        "repository": {
          "pullRequest": {
            "reviewThreads": {
              "nodes": [
                {
                  "id": "PRRT_1",
                  "isResolved": $resolvedFlag,
                  "isOutdated": false,
                  "path": "src/App.kt",
                  "line": 10,
                  "diffSide": "RIGHT",
                  "comments": { "nodes": [] }
                }
              ]
            }
          }
        }
      }
    }
    """.trimIndent()

private const val REPLY_THREAD_JSON =
    """{"data":{"addPullRequestReviewThreadReply":{"comment":{"id":"PRRC_2","databaseId":2,""" +
        """"body":"Reply","createdAt":"2026-01-01T00:00:00Z","state":"PENDING",""" +
        """"author":{"login":"reviewer1","avatarUrl":""}}}}}"""

private const val ADD_THREAD_JSON =
    """{"data":{"addPullRequestReviewThread":{"thread":{"id":"PRRT_new","isResolved":false,""" +
        """"isOutdated":false,"path":"src/App.kt","line":20,"diffSide":"RIGHT","comments":{"nodes":[]}}}}}"""

private const val START_REVIEW_JSON =
    """{"data":{"addPullRequestReview":{"pullRequestReview":{"id":"PRR_started","databaseId":300,""" +
        """"body":"","state":"PENDING","author":{"login":"reviewer1"},"comments":{"totalCount":0}}}}}"""

private const val SUBMIT_REVIEW_JSON =
    """{"data":{"submitPullRequestReview":{"pullRequestReview":{"id":"PRR_started","state":"COMMENTED","body":""}}}}"""

private const val DELETE_REVIEW_JSON =
    """{"data":{"deletePullRequestReview":{"pullRequestReview":{"id":"PRR_started"}}}}"""
