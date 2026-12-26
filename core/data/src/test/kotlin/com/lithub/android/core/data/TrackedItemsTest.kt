package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.NotificationFlagProjection
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKey
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.buildTrackedRepoSearchQueries
import com.lithub.android.core.model.buildTrackedSearchQuery
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubIssueDto
import com.lithub.android.core.network.GitHubLabelDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubPullRequestDto
import com.lithub.android.core.network.GraphQlRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

class TrackedItemsTest {
    @Test
    fun buildTrackedSearchQuery_assignedAll() {
        assertEquals(
            "is:open assignee:@me",
            buildTrackedSearchQuery(TrackedFilter.ASSIGNED, TrackedItemKind.ALL),
        )
    }

    @Test
    fun buildTrackedSearchQuery_assignedIssuesOnly() {
        assertEquals(
            "is:open is:issue assignee:@me",
            buildTrackedSearchQuery(TrackedFilter.ASSIGNED, TrackedItemKind.ISSUE),
        )
    }

    @Test
    fun buildTrackedSearchQuery_reviewRequestedAlwaysForcesPr() {
        assertEquals(
            "is:open is:pr review-requested:@me",
            buildTrackedSearchQuery(TrackedFilter.REVIEW_REQUESTED, TrackedItemKind.ISSUE),
        )
    }

    @Test
    fun buildTrackedSearchQuery_authoredIncludeClosed() {
        assertEquals(
            "is:pr author:@me",
            buildTrackedSearchQuery(TrackedFilter.AUTHORED, TrackedItemKind.PR, includeClosed = true),
        )
    }

    @Test
    fun buildTrackedSearchQuery_mentioned() {
        assertEquals(
            "is:open mentions:@me",
            buildTrackedSearchQuery(TrackedFilter.MENTIONED, TrackedItemKind.ALL),
        )
    }

    @Test
    fun buildTrackedSearchQuery_pinnedReturnsNull() {
        assertNull(buildTrackedSearchQuery(TrackedFilter.PINNED, TrackedItemKind.ALL))
    }

    @Test
    fun trackedItemKey_buildsStableKeyAndUrl() {
        val prKey = TrackedItemKey("XiHale", "LitHub", 42, isPullRequest = true)
        assertEquals("xihale/lithub#42", prKey.stableKey)
        assertEquals("https://github.com/XiHale/LitHub/pull/42", prKey.githubUrl)

        val issueKey = TrackedItemKey("XiHale", "LitHub", 7, isPullRequest = false)
        assertEquals("xihale/lithub#7", issueKey.stableKey)
        assertEquals("https://github.com/XiHale/LitHub/issues/7", issueKey.githubUrl)
    }

    @Test
    fun fromStorageKey_fallsBackSafely() {
        assertEquals(TrackedFilter.ASSIGNED, TrackedFilter.fromStorageKey("unknown"))
        assertEquals(TrackedFilter.REVIEW_REQUESTED, TrackedFilter.fromStorageKey("review_requested"))
        assertEquals(TrackedFilter.MAINTAINED, TrackedFilter.fromStorageKey("maintained"))
        assertEquals(TrackedItemKind.ALL, TrackedItemKind.fromStorageKey(null))
        assertEquals(TrackedItemKind.PR, TrackedItemKind.fromStorageKey("PR"))
    }

    @Test
    fun maintainedFilter_hasExpectedLabelAndNullSearchQuery() {
        assertEquals("Maintained", TrackedFilter.MAINTAINED.label)
        assertNull(buildTrackedSearchQuery(TrackedFilter.MAINTAINED, TrackedItemKind.ALL))
        assertNull(buildTrackedSearchQuery(TrackedFilter.MAINTAINED, TrackedItemKind.PR))
        assertNull(buildTrackedSearchQuery(TrackedFilter.MAINTAINED, TrackedItemKind.ISSUE))
    }

    @Test
    fun buildTrackedRepoSearchQueries_supportsKindQualifiers() {
        val repos = listOf("XiHale/LitHub", "google/gson")
        assertEquals(
            listOf("is:open repo:XiHale/LitHub repo:google/gson"),
            buildTrackedRepoSearchQueries(repos, TrackedItemKind.ALL),
        )
        assertEquals(
            listOf("is:open is:pr repo:XiHale/LitHub repo:google/gson"),
            buildTrackedRepoSearchQueries(repos, TrackedItemKind.PR),
        )
        assertEquals(
            listOf("is:open is:issue repo:XiHale/LitHub repo:google/gson"),
            buildTrackedRepoSearchQueries(repos, TrackedItemKind.ISSUE),
        )
    }

    @Test
    fun buildTrackedRepoSearchQueries_trimsDeduplicatesAndFiltersInvalid() {
        val repos =
            listOf(
                "  XiHale/LitHub  ",
                "xihale/lithub",
                "",
                "missing-slash",
                "a/b/c",
                "/no-owner",
                "no-repo/",
                "bad owner/repo",
                "valid.org/my_repo-1",
            )
        assertEquals(
            listOf("is:open repo:XiHale/LitHub repo:valid.org/my_repo-1"),
            buildTrackedRepoSearchQueries(repos, TrackedItemKind.ALL),
        )
        assertEquals(
            emptyList<String>(),
            buildTrackedRepoSearchQueries(listOf("", "invalid", "a/b/c"), TrackedItemKind.ALL),
        )
    }

    @Test
    fun buildTrackedRepoSearchQueries_chunksWithinMaxLengthAndGitHubCap() {
        val repos = (1..20).map { "organization/repository-name-$it" }
        val chunked = buildTrackedRepoSearchQueries(repos, TrackedItemKind.PR, maxQueryLength = 80)
        assertTrue(chunked.size > 1)
        assertTrue(chunked.all { it.startsWith("is:open is:pr repo:") && it.length <= 80 })
        assertEquals(
            repos.map { "repo:$it" }.toSet(),
            chunked.flatMap { q -> q.split(" ").filter { it.startsWith("repo:") } }.toSet(),
        )

        val capped = buildTrackedRepoSearchQueries(repos, TrackedItemKind.ALL, maxQueryLength = 500)
        assertTrue(capped.all { it.length <= 256 })

        assertEquals(
            emptyList<String>(),
            buildTrackedRepoSearchQueries(
                listOf("owner/very-long-repository-name"),
                TrackedItemKind.ISSUE,
                maxQueryLength = 20,
            ),
        )
    }

    @Test
    fun fetchTrackedItems_pinnedBatches20ItemsInSingleGraphQlCall() =
        runBlocking {
            val keys =
                (1..20).map { i ->
                    TrackedItemKey(
                        owner = "org-$i",
                        repo = "repo-$i",
                        number = 100 + i,
                        isPullRequest = i % 2 == 1,
                    )
                }
            val graphQlCalls = AtomicInteger(0)
            val restPrCalls = AtomicInteger(0)
            val restIssueCalls = AtomicInteger(0)
            var capturedRequest: GraphQlRequestDto? = null

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "executeGraphQl" -> {
                            graphQlCalls.incrementAndGet()
                            val req = args!![0] as GraphQlRequestDto
                            capturedRequest = req
                            buildJsonObject {
                                put(
                                    "data",
                                    buildJsonObject {
                                        keys.forEachIndexed { index, key ->
                                            val state =
                                                when {
                                                    key.isPullRequest && index == 0 -> "MERGED"
                                                    key.isPullRequest && index == 2 -> "CLOSED"
                                                    key.isPullRequest -> "OPEN"
                                                    index == 1 -> "CLOSED"
                                                    else -> "OPEN"
                                                }
                                            val authorJson =
                                                if (index == 0) {
                                                    JsonNull
                                                } else {
                                                    buildJsonObject { put("login", "author-$index") }
                                                }
                                            val updatedAt = if (index == 1) "" else "2026-01-15T12:00:00Z"
                                            val createdAt = "2026-01-10T12:00:00Z"
                                            put(
                                                "item$index",
                                                buildJsonObject {
                                                    put(
                                                        "issueOrPullRequest",
                                                        buildJsonObject {
                                                            put(
                                                                "__typename",
                                                                if (key.isPullRequest) "PullRequest" else "Issue",
                                                            )
                                                            put("number", key.number)
                                                            put("title", "Title #$index")
                                                            put("state", state)
                                                            put("author", authorJson)
                                                            put("updatedAt", updatedAt)
                                                            put("createdAt", createdAt)
                                                            put(
                                                                "labels",
                                                                buildJsonObject {
                                                                    put(
                                                                        "nodes",
                                                                        JsonArray(
                                                                            listOf(
                                                                                buildJsonObject {
                                                                                    put(
                                                                                        "name",
                                                                                        "label-$index",
                                                                                    )
                                                                                },
                                                                            ),
                                                                        ),
                                                                    )
                                                                },
                                                            )
                                                            if (!key.isPullRequest) {
                                                                put(
                                                                    "comments",
                                                                    buildJsonObject { put("totalCount", index + 3) },
                                                                )
                                                            }
                                                        },
                                                    )
                                                },
                                            )
                                        }
                                    },
                                )
                            }
                        }
                        "getPullRequest" -> {
                            restPrCalls.incrementAndGet()
                            throw AssertionError("REST getPullRequest should not be called when GraphQL succeeds")
                        }
                        "getIssue" -> {
                            restIssueCalls.incrementAndGet()
                            throw AssertionError("REST getIssue should not be called when GraphQL succeeds")
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository = createRepository(pinnedKeys = keys, api = api)
            val result =
                repository.fetchTrackedItems(
                    filter = TrackedFilter.PINNED,
                    kind = TrackedItemKind.ALL,
                    forceRefresh = true,
                )

            assertTrue(result.isSuccess)
            assertEquals(1, graphQlCalls.get())
            assertEquals(0, restPrCalls.get())
            assertEquals(0, restIssueCalls.get())

            val req = requireNotNull(capturedRequest)
            // Raw owner/repo strings must be bound via variables, never interpolated into query text.
            keys.forEachIndexed { index, key ->
                assertFalse(req.query.contains(key.owner))
                assertFalse(req.query.contains(key.repo))
                assertEquals(
                    key.owner,
                    req.variables
                        ?.get("owner$index")
                        ?.jsonPrimitive
                        ?.content,
                )
                assertEquals(
                    key.repo,
                    req.variables
                        ?.get("repo$index")
                        ?.jsonPrimitive
                        ?.content,
                )
                assertEquals(
                    key.number,
                    req.variables
                        ?.get("number$index")
                        ?.jsonPrimitive
                        ?.intOrNull,
                )
            }

            val items = result.getOrThrow()
            assertEquals(20, items.size)
            items.forEachIndexed { index, summary ->
                val key = keys[index]
                assertEquals(key.owner, summary.owner)
                assertEquals(key.repo, summary.repo)
                assertEquals(key.number, summary.number)
                assertEquals("Title #$index", summary.title)
                assertEquals(key.isPullRequest, summary.isPullRequest)
                assertEquals(listOf("label-$index"), summary.labels)
                assertTrue(summary.isPinnedManual)
            }
            assertEquals("MERGED", items[0].state)
            assertEquals("", items[0].author)
            assertEquals("CLOSED", items[1].state)
            assertEquals(4, items[1].commentsCount)
            assertEquals("2026-01-10T12:00:00Z", items[1].updatedAt)
            assertEquals("CLOSED", items[2].state)
            assertEquals(0, items[2].commentsCount)
        }

    @Test
    fun fetchTrackedItems_pinnedPartialGraphQlErrorsPreservesValidItemsInOrder() =
        runBlocking {
            val keys =
                listOf(
                    TrackedItemKey("org", "repo", 1, isPullRequest = true),
                    TrackedItemKey("org", "repo", 2, isPullRequest = false),
                    TrackedItemKey("deleted-org", "missing-repo", 3, isPullRequest = true),
                    TrackedItemKey("org", "repo", 4, isPullRequest = false),
                )
            val graphQlCalls = AtomicInteger(0)
            val restCalls = AtomicInteger(0)

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "executeGraphQl" -> {
                            graphQlCalls.incrementAndGet()
                            Json.parseToJsonElement(
                                """
                                {
                                  "data": {
                                    "item0": {
                                      "issueOrPullRequest": {
                                        "__typename": "PullRequest",
                                        "number": 1,
                                        "title": "First PR",
                                        "state": "OPEN",
                                        "author": { "login": "alice" },
                                        "updatedAt": "2026-01-15T12:00:00Z",
                                        "createdAt": "2026-01-10T12:00:00Z",
                                        "labels": { "nodes": [{ "name": "enhancement" }] }
                                      }
                                    },
                                    "item1": {
                                      "issueOrPullRequest": null
                                    },
                                    "item2": null,
                                    "item3": {
                                      "issueOrPullRequest": {
                                        "__typename": "Issue",
                                        "number": 4,
                                        "title": "Fourth Issue",
                                        "state": "OPEN",
                                        "author": { "login": "bob" },
                                        "updatedAt": "2026-01-16T12:00:00Z",
                                        "createdAt": "2026-01-11T12:00:00Z",
                                        "labels": { "nodes": [] },
                                        "comments": { "totalCount": 5 }
                                      }
                                    }
                                  },
                                  "errors": [
                                    { "message": "Could not resolve to an issue or pull request with the number of 2." },
                                    { "message": "Could not resolve to a Repository with the name 'deleted-org/missing-repo'." }
                                  ]
                                }
                                """.trimIndent(),
                            ) as JsonObject
                        }
                        "getPullRequest", "getIssue" -> {
                            restCalls.incrementAndGet()
                            throw AssertionError("REST fallback should not run when GraphQL returns partial data")
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository = createRepository(pinnedKeys = keys, api = api)
            val result =
                repository.fetchTrackedItems(
                    filter = TrackedFilter.PINNED,
                    kind = TrackedItemKind.ALL,
                    forceRefresh = true,
                )

            assertTrue(result.isSuccess)
            assertEquals(1, graphQlCalls.get())
            assertEquals(0, restCalls.get())

            val items = result.getOrThrow()
            assertEquals(listOf(1, 4), items.map { it.number })
            assertEquals("First PR", items[0].title)
            assertEquals("alice", items[0].author)
            assertTrue(items[0].isPullRequest)
            assertTrue(items[0].isPinnedManual)
            assertEquals("Fourth Issue", items[1].title)
            assertEquals("bob", items[1].author)
            assertFalse(items[1].isPullRequest)
            assertEquals(5, items[1].commentsCount)
            assertTrue(items[1].isPinnedManual)
        }

    @Test
    fun fetchTrackedItems_pinnedFallsBackToRestOnGraphQlTransportError() =
        runBlocking {
            val keys =
                listOf(
                    TrackedItemKey("square", "okhttp", 10, isPullRequest = true),
                    TrackedItemKey("square", "okhttp", 20, isPullRequest = false),
                )
            val graphQlCalls = AtomicInteger(0)
            val restPrCalls = AtomicInteger(0)
            val restIssueCalls = AtomicInteger(0)

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "executeGraphQl" -> {
                            graphQlCalls.incrementAndGet()
                            throw IOException("GraphQL endpoint unreachable")
                        }
                        "getPullRequest" -> {
                            restPrCalls.incrementAndGet()
                            GitHubPullRequestDto(
                                id = 10L,
                                number = 10,
                                title = "Fallback PR",
                                state = "closed",
                                merged = true,
                                user = GitHubOwnerDto(login = "pr-author"),
                                updatedAt = "2026-01-15T12:00:00Z",
                                createdAt = "2026-01-10T12:00:00Z",
                                labels = listOf(GitHubLabelDto(name = "bug")),
                            )
                        }
                        "getIssue" -> {
                            restIssueCalls.incrementAndGet()
                            GitHubIssueDto(
                                id = 20L,
                                number = 20,
                                title = "Fallback Issue",
                                state = "open",
                                user = GitHubOwnerDto(login = "issue-author"),
                                updatedAt = "2026-01-16T12:00:00Z",
                                createdAt = "2026-01-11T12:00:00Z",
                                labels = listOf(GitHubLabelDto(name = "help wanted")),
                                comments = 7,
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository = createRepository(pinnedKeys = keys, api = api)
            val result =
                repository.fetchTrackedItems(
                    filter = TrackedFilter.PINNED,
                    kind = TrackedItemKind.ALL,
                    forceRefresh = true,
                )

            assertTrue(result.isSuccess)
            assertEquals(1, graphQlCalls.get())
            assertEquals(1, restPrCalls.get())
            assertEquals(1, restIssueCalls.get())

            val items = result.getOrThrow()
            assertEquals(2, items.size)
            assertEquals("Fallback PR", items[0].title)
            assertEquals("MERGED", items[0].state)
            assertTrue(items[0].isPullRequest)
            assertTrue(items[0].isPinnedManual)
            assertEquals("Fallback Issue", items[1].title)
            assertEquals("OPEN", items[1].state)
            assertFalse(items[1].isPullRequest)
            assertEquals(7, items[1].commentsCount)
            assertTrue(items[1].isPinnedManual)
        }

    @Test
    fun fetchTrackedItems_pinnedFallsBackToRestWhenGraphQlReturnsNoData() =
        runBlocking {
            val keys =
                listOf(
                    TrackedItemKey("square", "okhttp", 11, isPullRequest = false),
                )
            val restIssueCalls = AtomicInteger(0)

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "executeGraphQl" ->
                            Json.parseToJsonElement(
                                """{ "errors": [{ "message": "Resource not accessible by integration" }] }""",
                            ) as JsonObject
                        "getIssue" -> {
                            restIssueCalls.incrementAndGet()
                            GitHubIssueDto(
                                id = 11L,
                                number = 11,
                                title = "REST Fallback Issue",
                                state = "open",
                                user = GitHubOwnerDto(login = "octocat"),
                                updatedAt = "2026-01-16T12:00:00Z",
                                createdAt = "2026-01-11T12:00:00Z",
                                comments = 2,
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository = createRepository(pinnedKeys = keys, api = api)
            val result =
                repository.fetchTrackedItems(
                    filter = TrackedFilter.PINNED,
                    kind = TrackedItemKind.ALL,
                    forceRefresh = true,
                )

            assertTrue(result.isSuccess)
            assertEquals(1, restIssueCalls.get())
            assertEquals(listOf("REST Fallback Issue"), result.getOrThrow().map { it.title })
        }

    @Test
    fun fetchTrackedItems_pinnedFiltersKindBeforeBuildingGraphQlBatch() =
        runBlocking {
            val keys =
                listOf(
                    TrackedItemKey("org", "repo", 1, isPullRequest = true),
                    TrackedItemKey("org", "repo", 2, isPullRequest = false),
                    TrackedItemKey("org", "repo", 3, isPullRequest = true),
                )
            val capturedNumbersByCall = mutableListOf<List<Int>>()

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "executeGraphQl" -> {
                            val req = args!![0] as GraphQlRequestDto
                            val numbers =
                                generateSequence(0) { it + 1 }
                                    .map { idx ->
                                        req.variables
                                            ?.get("number$idx")
                                            ?.jsonPrimitive
                                            ?.intOrNull
                                    }.takeWhile { it != null }
                                    .filterNotNull()
                                    .toList()
                            capturedNumbersByCall += numbers
                            buildJsonObject {
                                put(
                                    "data",
                                    buildJsonObject {
                                        numbers.forEachIndexed { idx, num ->
                                            val isPr = keys.first { it.number == num }.isPullRequest
                                            put(
                                                "item$idx",
                                                buildJsonObject {
                                                    put(
                                                        "issueOrPullRequest",
                                                        buildJsonObject {
                                                            put("__typename", if (isPr) "PullRequest" else "Issue")
                                                            put("number", num)
                                                            put("title", "Item #$num")
                                                            put("state", "OPEN")
                                                            put("author", buildJsonObject { put("login", "octocat") })
                                                            put("updatedAt", "2026-01-15T12:00:00Z")
                                                            put("createdAt", "2026-01-10T12:00:00Z")
                                                            put(
                                                                "labels",
                                                                buildJsonObject {
                                                                    put("nodes", JsonArray(emptyList()))
                                                                },
                                                            )
                                                        },
                                                    )
                                                },
                                            )
                                        }
                                    },
                                )
                            }
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository = createRepository(pinnedKeys = keys, api = api)

            val allItems =
                repository
                    .fetchTrackedItems(
                        TrackedFilter.PINNED,
                        TrackedItemKind.ALL,
                        forceRefresh = true,
                    ).getOrThrow()
            val prItems =
                repository
                    .fetchTrackedItems(
                        TrackedFilter.PINNED,
                        TrackedItemKind.PR,
                        forceRefresh = true,
                    ).getOrThrow()
            val issueItems =
                repository
                    .fetchTrackedItems(
                        TrackedFilter.PINNED,
                        TrackedItemKind.ISSUE,
                        forceRefresh = true,
                    ).getOrThrow()

            assertEquals(listOf(1, 2, 3), allItems.map { it.number })
            assertEquals(listOf(1, 3), prItems.map { it.number })
            assertEquals(listOf(2), issueItems.map { it.number })
            assertEquals(
                listOf(listOf(1, 2, 3), listOf(1, 3), listOf(2)),
                capturedNumbersByCall,
            )
        }

    @Test
    fun fetchTrackedItems_pinnedPropagatesCancellationWithoutRestFallback() =
        runBlocking {
            val keys = listOf(TrackedItemKey("org", "repo", 1, isPullRequest = true))
            val restCalls = AtomicInteger(0)

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "executeGraphQl" -> throw CancellationException("cancelled")
                        "getPullRequest", "getIssue" -> {
                            restCalls.incrementAndGet()
                            throw AssertionError("REST fallback must not run on CancellationException")
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository = createRepository(pinnedKeys = keys, api = api)
            try {
                repository.fetchTrackedItems(
                    filter = TrackedFilter.PINNED,
                    kind = TrackedItemKind.ALL,
                    forceRefresh = true,
                )
                fail("Expected CancellationException to be propagated")
            } catch (_: CancellationException) {
                assertEquals(0, restCalls.get())
            }
        }

    private fun createRepository(
        pinnedKeys: List<TrackedItemKey>,
        api: GitHubApiService,
    ): DefaultLitHubRepository =
        DefaultLitHubRepository(
            repoDao = NoOpRepoDao(),
            notificationDao = NoOpNotificationDao(),
            preferences = PinnedUserPreferencesStore(pinnedKeys),
            apiService = api,
        )

    private fun fakeApi(handler: (methodName: String, args: Array<Any?>?) -> Any?): GitHubApiService =
        Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, args ->
            handler(method.name, args)
        } as GitHubApiService

    private class PinnedUserPreferencesStore(
        pinnedKeys: List<TrackedItemKey>,
    ) : UserPreferencesStore {
        private val pinnedFlow = MutableStateFlow(pinnedKeys)
        private val cachedUserState =
            MutableStateFlow<GitHubUser?>(
                GitHubUser(login = "octocat", name = "Octocat", avatarUrl = ""),
            )
        private val clientIdState = MutableStateFlow<String?>(null)
        private val themeState = MutableStateFlow(ThemeMode.LIGHT)
        private val codeThemeState = MutableStateFlow(CodeTheme.VITESSE)
        private val dynamicColorState = MutableStateFlow(false)
        private var pendingPkce: PendingPkceSession? = null

        override val oauthClientIdFlow: Flow<String?> = clientIdState
        override val cachedUserFlow: Flow<GitHubUser?> = cachedUserState
        override val themeMode: Flow<ThemeMode> = themeState

        override fun observeCodeTheme(): Flow<CodeTheme> = codeThemeState

        override fun observeDynamicColor(): Flow<Boolean> = dynamicColorState

        override suspend fun setThemeMode(mode: ThemeMode) {
            themeState.value = mode
        }

        override suspend fun setCodeTheme(theme: CodeTheme) {
            codeThemeState.value = theme
        }

        override suspend fun setDynamicColor(enabled: Boolean) {
            dynamicColorState.value = enabled
        }

        override suspend fun getAccessToken(): String? = "ghp_test_token"

        override suspend fun setAccessToken(token: String?) {}

        override suspend fun setOAuthClientId(clientId: String?) {
            clientIdState.value = clientId
        }

        override suspend fun setCachedUser(user: GitHubUser?) {
            cachedUserState.value = user
        }

        override suspend fun getPendingPkceSession(): PendingPkceSession? = pendingPkce

        override suspend fun setPendingPkceSession(session: PendingPkceSession?) {
            pendingPkce = session
        }

        override suspend fun clearAuthSession() {}

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = pinnedFlow
    }

    private class NoOpRepoDao : RepoDao {
        override fun observeAll(): Flow<List<RepoEntity>> = flowOf(emptyList())

        override fun observeAllSummaries(): Flow<List<com.lithub.android.core.database.RepoSummaryProjection>> =
            flowOf(emptyList())

        override fun observeCount(): Flow<Int> = flowOf(0)

        override fun observeTopSummaries(
            limit: Int,
        ): Flow<List<com.lithub.android.core.database.RepoSummaryProjection>> = flowOf(emptyList())

        override fun observeByFullName(
            owner: String,
            name: String,
        ): Flow<RepoEntity?> = flowOf(null)

        override suspend fun getAllOnce(): List<RepoEntity> = emptyList()

        override suspend fun getByFullName(
            owner: String,
            name: String,
        ): RepoEntity? = null

        override suspend fun upsertAll(repos: List<RepoEntity>) {}

        override suspend fun toggleStar(repoId: String) {}

        override suspend fun clearAllPinned() {}

        override suspend fun unpinNotIn(pinnedIds: List<String>) {}

        override suspend fun pinIds(pinnedIds: List<String>) {}

        override suspend fun count(): Int = 0

        override suspend fun deleteAll() {}
    }

    private class NoOpNotificationDao : NotificationDao {
        override fun observeAll(): Flow<List<NotificationEntity>> = flowOf(emptyList())

        override fun observeUnreadCount(): Flow<Int> = flowOf(0)

        override suspend fun getAllOnce(): List<NotificationEntity> = emptyList()

        override suspend fun getFlagsByIds(ids: List<String>): List<NotificationFlagProjection> = emptyList()

        override suspend fun upsertAll(notifications: List<NotificationEntity>) {}

        override suspend fun markDone(id: String) {}

        override suspend fun unmarkDone(id: String) {}

        override suspend fun toggleSaved(id: String) {}

        override suspend fun markRead(id: String) {}

        override suspend fun markUnread(id: String) {}

        override suspend fun markDoneIds(ids: List<String>) {}

        override suspend fun markReadIds(ids: List<String>) {}

        override suspend fun markUnreadIds(ids: List<String>) {}

        override suspend fun toggleSavedIds(ids: List<String>) {}

        override suspend fun markAllRead() {}

        override suspend fun count(): Int = 0

        override suspend fun deleteAll() {}
    }
}
