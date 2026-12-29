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
import com.lithub.android.core.network.GitHubCheckRunAnnotationDto
import com.lithub.android.core.network.GitHubCheckRunAppDto
import com.lithub.android.core.network.GitHubCheckRunDto
import com.lithub.android.core.network.GitHubCheckRunOutputDto
import com.lithub.android.core.network.GitHubIssueDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubPullRequestDto
import com.lithub.android.core.network.GitHubPullRequestFileDto
import com.lithub.android.core.network.GitHubPullRequestReviewDto
import com.lithub.android.core.network.GitHubSearchIssueItemDto
import com.lithub.android.core.network.GitHubSearchIssuesResponseDto
import com.lithub.android.core.network.GraphQlRequestDto
import com.lithub.android.core.network.LockIssueRequestDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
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

class Phase2WaveAContractTest {
    private class InMemoryRepoDao : RepoDao {
        private val state = MutableStateFlow<List<RepoEntity>>(emptyList())

        override fun observeAll(): Flow<List<RepoEntity>> = state

        override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> =
            state.map { list -> list.map { it.toSummaryProjection() } }

        override fun observeCount(): Flow<Int> = state.map { it.size }

        override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> =
            state.map { list -> list.take(limit).map { it.toSummaryProjection() } }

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

        override fun observeUnreadCount(): Flow<Int> = state.map { list -> list.count { it.isUnread && !it.isDone } }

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

        override suspend fun toggleSaved(id: String) = Unit

        override suspend fun markRead(id: String) = Unit

        override suspend fun markUnread(id: String) = Unit

        override suspend fun markDoneIds(ids: List<String>) = Unit

        override suspend fun markReadIds(ids: List<String>) = Unit

        override suspend fun markUnreadIds(ids: List<String>) = Unit

        override suspend fun toggleSavedIds(ids: List<String>) = Unit

        override suspend fun markAllRead() = Unit

        override suspend fun count(): Int = state.value.size

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class FakePreferences(
        var token: String? = "ghp_test",
    ) : UserPreferencesStore {
        override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
        override val cachedUserFlow: Flow<GitHubUser?> = MutableStateFlow(null)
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

    private fun newRepo(
        api: GitHubApiService,
        token: String? = "ghp_test",
    ) = DefaultLitHubRepository(
        repoDao = InMemoryRepoDao(),
        notificationDao = InMemoryNotificationDao(),
        preferences = FakePreferences(token = token),
        apiService = api,
    )

    private fun samplePolymorphicTimelineJson(): List<JsonObject> =
        listOf(
            """
            {"event":"committed","sha":"abc1234def5678","message":"feat: add timeline",
             "author":{"name":"Alice","date":"2026-01-01T00:00:00Z"}}
            """.trimIndent(),
            """
            {"id":901,"event":"labeled",
                          "actor": { "login": "bob", "avatar_url": "https://avatars.example/bob" },
             "created_at":"2026-01-02T00:00:00Z","label":{"name":"enhancement","color":"a2eeef"}}
            """.trimIndent(),
            """
            {"id":902,"event":"renamed",
                          "actor": { "login": "carol", "avatar_url": "https://avatars.example/carol" },
             "created_at":"2026-01-03T00:00:00Z","rename":{"from":"Old title","to":"New title"}}
            """.trimIndent(),
            """
            {"id":903,"event":"locked","actor":{"login":"mod"},
             "lock_reason":"resolved","created_at":"2026-01-04T00:00:00Z"}
            """.trimIndent(),
            """
            {"id":904,"event":"reviewed",
                          "user": { "login": "reviewer1", "avatar_url": "https://avatars.example/r1" },
             "state":"approved","body":"LGTM!","submitted_at":"2026-01-05T00:00:00Z"}
            """.trimIndent(),
            """
            {"id":905,"event":"review_requested","actor":{"login":"alice"},
             "requested_reviewer":{"login":"dave"},"created_at":"2026-01-06T00:00:00Z"}
            """.trimIndent(),
        ).map { Json.parseToJsonElement(it) as JsonObject }

    @Test
    fun `getIssueTimelinePaged maps polymorphic GitHub timeline events and getPullRequestReviews maps reviews`() =
        runBlocking {
            val timelineJson = samplePolymorphicTimelineJson()
            val api =
                fakeApi { method, _ ->
                    when (method) {
                        "getIssueTimeline" -> responseWithLink(timelineJson)
                        "getPullRequestReviews" ->
                            listOf(
                                GitHubPullRequestReviewDto(
                                    id = 77L,
                                    user =
                                        GitHubOwnerDto(
                                            login = "reviewer1",
                                            avatarUrl = "https://avatars.example/r1",
                                        ),
                                    state = "CHANGES_REQUESTED",
                                    body = "Please add tests",
                                    submittedAt = "2026-01-05T00:00:00Z",
                                ),
                            )
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo = newRepo(api)

            val events = repo.getIssueTimelinePaged("octocat", "hello", 12, page = 1).getOrThrow().items
            assertEquals(6, events.size)
            assertEquals("committed", events[0].eventType)
            assertEquals("abc1234def5678", events[0].commitSha)
            assertEquals("feat: add timeline", events[0].commitMessage)
            assertEquals("Alice", events[0].actorLogin)
            assertEquals("labeled", events[1].eventType)
            assertEquals("enhancement", events[1].labelName)
            assertEquals("a2eeef", events[1].labelColor)
            assertEquals("renamed", events[2].eventType)
            assertEquals("Old title", events[2].renameFrom)
            assertEquals("New title", events[2].renameTo)
            assertEquals("locked", events[3].eventType)
            assertEquals("resolved", events[3].lockReason)
            assertEquals("reviewed", events[4].eventType)
            assertEquals("approved", events[4].reviewState)
            assertEquals("LGTM!", events[4].body)
            assertEquals("reviewer1", events[4].actorLogin)
            assertEquals("review_requested", events[5].eventType)
            assertEquals("dave", events[5].targetLogin)

            val reviews = repo.getPullRequestReviews("octocat", "hello", 12).getOrThrow()
            assertEquals(1, reviews.size)
            assertEquals(77L, reviews[0].id)
            assertEquals("reviewer1", reviews[0].reviewerLogin)
            assertEquals("CHANGES_REQUESTED", reviews[0].state)
            assertEquals("Please add tests", reviews[0].body)
        }

    @Test
    fun `getIssueTimelinePaged fetches single page on 500-event thread and preserves page offsets`() =
        runBlocking {
            val requestedPages = mutableListOf<Int>()
            val api =
                fakeApi { method, args ->
                    when (method) {
                        "getIssueTimeline" -> {
                            val callArgs = requireNotNull(args)
                            val perPage = callArgs[3] as Int
                            val page = callArgs[4] as Int
                            requestedPages += page
                            val items =
                                (0 until perPage).map { idx ->
                                    val globalIndex = (page - 1) * perPage + idx
                                    // Include an event without explicit id to verify stable
                                    // (safePage - 1) * perPage + index offset
                                    if (idx == 0) {
                                        Json.parseToJsonElement(
                                            """
                                            {
                                              "event": "labeled",
                                              "actor": { "login": "bot" },
                                              "created_at": "2026-01-01T00:00:00Z",
                                              "label": { "name": "triage-$globalIndex", "color": "ededed" }
                                            }
                                            """.trimIndent(),
                                        ) as JsonObject
                                    } else {
                                        Json.parseToJsonElement(
                                            """
                                            {
                                              "id": ${1000 + globalIndex},
                                              "event": "commented",
                                              "actor": { "login": "user$globalIndex" },
                                              "body": "Comment #$globalIndex",
                                              "created_at": "2026-01-01T00:00:00Z"
                                            }
                                            """.trimIndent(),
                                        ) as JsonObject
                                    }
                                }
                            val baseUrl = "https://api.github.com/repos/octocat/hello/issues/42/timeline?per_page=100"
                            val linkHeader =
                                when (page) {
                                    1 -> "<$baseUrl&page=2>; rel=\"next\", <$baseUrl&page=5>; rel=\"last\""
                                    5 -> "<$baseUrl&page=1>; rel=\"first\", <$baseUrl&page=4>; rel=\"prev\""
                                    else -> "<$baseUrl&page=${page + 1}>; rel=\"next\", <$baseUrl&page=5>; rel=\"last\""
                                }
                            responseWithLink(items, linkHeader = linkHeader)
                        }
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo = newRepo(api)

            val page1 = repo.getIssueTimelinePaged("octocat", "hello", 42, page = 1).getOrThrow()
            assertEquals(listOf(1), requestedPages)
            assertEquals(100, page1.items.size)
            assertEquals(1, page1.page)
            assertTrue(page1.hasNextPage)
            assertEquals(5, page1.lastPage)
            assertEquals("labeled-0", page1.items[0].id)

            // Page 2 preserves stable ID offset = (2 - 1) * 100 + 0 = 100
            requestedPages.clear()
            val page2 = repo.getIssueTimelinePaged("octocat", "hello", 42, page = 2).getOrThrow()
            assertEquals(listOf(2), requestedPages)
            assertEquals("labeled-100", page2.items[0].id)
            assertTrue(page2.hasNextPage)
            assertEquals(5, page2.lastPage)

            // Final page reports hasNextPage = false and lastPage = 5
            requestedPages.clear()
            val page5 = repo.getIssueTimelinePaged("octocat", "hello", 42, page = 5).getOrThrow()
            assertEquals(listOf(5), requestedPages)
            assertEquals("labeled-400", page5.items[0].id)
            assertFalse(page5.hasNextPage)
            assertEquals(5, page5.lastPage)
        }

    @Test
    fun `review threads parse full comment metadata and support reply, multi-line create, and mark file viewed`() =
        runBlocking {
            val capturedGraphQl = mutableListOf<GraphQlRequestDto>()
            val api =
                fakeApi { method, args ->
                    when (method) {
                        "getPullRequest" ->
                            GitHubPullRequestDto(
                                id = 55L,
                                nodeId = "PR_kwDO_node_55",
                                number = 55,
                                title = "Deep review",
                            )
                        "getPullRequestFiles" ->
                            listOf(
                                GitHubPullRequestFileDto(
                                    filename = "src/Main.kt",
                                    status = "modified",
                                    additions = 3,
                                    deletions = 1,
                                ),
                            )
                        "executeGraphQl" -> {
                            val req = args?.firstOrNull() as GraphQlRequestDto
                            capturedGraphQl.add(req)
                            when {
                                req.query.contains("reviewThreads(first: 100)") ->
                                    Json.parseToJsonElement(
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
                                                      "isOutdated": true,
                                                      "path": "src/Main.kt",
                                                      "line": null,
                                                      "originalLine": 42,
                                                      "startLine": null,
                                                      "originalStartLine": 38,
                                                      "diffSide": "LEFT",
                                                      "comments": {
                                                        "nodes": [
                                                          {
                                                            "id": "PRRC_1",
                                                            "databaseId": 1001,
                                                            "body": "Consider extracting helper",
                                                            "createdAt": "2026-01-01T10:00:00Z",
                                                            "author": { "login": "alice", "avatarUrl": "https://avatars.example/alice" }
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
                                    ) as JsonObject
                                req.query.contains("addPullRequestReviewThreadReply") ->
                                    Json.parseToJsonElement(
                                        """
                                        {
                                          "data": {
                                            "addPullRequestReviewThreadReply": {
                                              "comment": {
                                                "id": "PRRC_2",
                                                "databaseId": 1002,
                                                "body": "Done!",
                                                "createdAt": "2026-01-01T11:00:00Z",
                                                "author": { "login": "bob", "avatarUrl": "https://avatars.example/bob" }
                                              }
                                            }
                                          }
                                        }
                                        """.trimIndent(),
                                    ) as JsonObject
                                req.query.contains("addPullRequestReviewThread(") ->
                                    Json.parseToJsonElement(
                                        """
                                        {
                                          "data": {
                                            "addPullRequestReviewThread": {
                                              "thread": {
                                                "id": "PRRT_NEW",
                                                "isResolved": false,
                                                "isOutdated": false,
                                                "path": "src/Main.kt",
                                                "line": 20,
                                                "startLine": 15,
                                                "diffSide": "RIGHT",
                                                "comments": {
                                                  "nodes": [
                                                    {
                                                      "id": "PRRC_NEW",
                                                      "databaseId": 2001,
                                                      "body": "Multi-line comment",
                                                      "createdAt": "2026-01-01T12:00:00Z",
                                                      "author": { "login": "alice", "avatarUrl": "https://avatars.example/alice" }
                                                    }
                                                  ]
                                                }
                                              }
                                            }
                                          }
                                        }
                                        """.trimIndent(),
                                    ) as JsonObject
                                req.query.contains("markFileAsViewed") || req.query.contains("unmarkFileAsViewed") ->
                                    buildJsonObject {
                                        put("data", buildJsonObject {})
                                    }
                                else -> error("Unexpected GraphQL query: ${req.query}")
                            }
                        }
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo = newRepo(api)

            val threads = repo.getPullRequestReviewThreads("octocat", "hello", 55).getOrThrow()
            assertEquals(1, threads.size)
            val t = threads[0]
            assertEquals("PRRT_1", t.threadId)
            assertEquals("src/Main.kt", t.path)
            assertEquals(42, t.line)
            assertEquals(38, t.startLine)
            assertEquals("LEFT", t.diffSide)
            assertTrue(t.isOutdated)
            assertEquals(listOf(1001L), t.commentDatabaseIds)
            assertEquals(1, t.comments.size)
            assertEquals("PRRC_1", t.comments[0].id)
            assertEquals("alice", t.comments[0].authorLogin)
            assertEquals("Consider extracting helper", t.comments[0].body)

            val reply = repo.replyToReviewThread("PRRT_1", "Done!").getOrThrow()
            assertEquals("PRRC_2", reply.id)
            assertEquals(1002L, reply.databaseId)
            assertEquals("bob", reply.authorLogin)

            val created =
                repo
                    .createPullRequestReviewThread(
                        owner = "octocat",
                        repo = "hello",
                        number = 55,
                        path = "src/Main.kt",
                        startLine = 15,
                        line = 20,
                        side = "RIGHT",
                        body = "Multi-line comment",
                    ).getOrThrow()
            assertEquals("PRRT_NEW", created.threadId)
            assertEquals(15, created.startLine)
            assertEquals(20, created.line)

            val createVars = capturedGraphQl[2].variables!!
            assertEquals("PR_kwDO_node_55", createVars["pullRequestId"]?.jsonPrimitive?.content)
            assertEquals(15, createVars["startLine"]?.jsonPrimitive?.int)
            assertEquals(20, createVars["line"]?.jsonPrimitive?.int)

            // Load diff files into cache then toggle viewed via GraphQL
            val initialFiles = repo.getDiffFiles("octocat/hello", 55)
            assertFalse(initialFiles[0].isViewed)

            repo.setPullRequestFileViewed("octocat", "hello", 55, "src/Main.kt", viewed = true).getOrThrow()
            assertTrue(capturedGraphQl.last().query.contains("markFileAsViewed"))
            assertTrue(repo.getDiffFiles("octocat/hello", 55)[0].isViewed)

            repo.setPullRequestFileViewed("octocat", "hello", 55, "src/Main.kt", viewed = false).getOrThrow()
            assertTrue(capturedGraphQl.last().query.contains("unmarkFileAsViewed"))
            assertFalse(repo.getDiffFiles("octocat/hello", 55)[0].isViewed)
        }

    @Test
    fun `check runs expose metadata and getCheckRunAnnotations maps annotations`() =
        runBlocking {
            val summary =
                listOf(
                    GitHubCheckRunDto(
                        id = 888L,
                        name = "Detekt",
                        status = "completed",
                        conclusion = "failure",
                        detailsUrl = "https://github.com/octocat/hello/actions/runs/55512345/job/888",
                        htmlUrl = "https://github.com/octocat/hello/runs/888",
                        app = GitHubCheckRunAppDto(slug = "github-actions"),
                        output = GitHubCheckRunOutputDto(title = "2 issues", summary = "Lint errors found"),
                    ),
                ).toCheckSummary()
            assertEquals(1, summary.runs.size)
            assertEquals(888L, summary.runs[0].checkRunId)
            assertEquals("github-actions", summary.runs[0].appSlug)
            assertEquals("2 issues", summary.runs[0].outputTitle)
            assertEquals("Lint errors found", summary.runs[0].outputSummary)
            assertEquals(55512345L, summary.runs[0].workflowRunId)

            val api =
                fakeApi { method, _ ->
                    when (method) {
                        "getCheckRunAnnotations" ->
                            listOf(
                                GitHubCheckRunAnnotationDto(
                                    path = "core/Foo.kt",
                                    startLine = 10,
                                    endLine = 12,
                                    annotationLevel = "failure",
                                    message = "Unused variable",
                                    title = "Detekt: UnusedPrivateMember",
                                ),
                            )
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo = newRepo(api)
            val annotations = repo.getCheckRunAnnotations("octocat", "hello", 888L).getOrThrow()
            assertEquals(1, annotations.size)
            assertEquals("core/Foo.kt", annotations[0].path)
            assertEquals(10, annotations[0].startLine)
            assertEquals(12, annotations[0].endLine)
            assertEquals("failure", annotations[0].annotationLevel)
            assertEquals("Unused variable", annotations[0].message)
            assertEquals("Detekt: UnusedPrivateMember", annotations[0].title)
        }

    @Test
    fun `toCheckSummary extracts workflowRunId from detailsUrl or htmlUrl and returns null when absent`() {
        val summary =
            listOf(
                GitHubCheckRunDto(
                    id = 1L,
                    name = "From detailsUrl",
                    status = "completed",
                    conclusion = "failure",
                    detailsUrl = "https://github.com/octocat/hello/actions/runs/9001/job/101",
                    htmlUrl = "https://github.com/octocat/hello/runs/1",
                    app = GitHubCheckRunAppDto(slug = "github-actions"),
                ),
                GitHubCheckRunDto(
                    id = 2L,
                    name = "Fallback htmlUrl",
                    status = "completed",
                    conclusion = "success",
                    detailsUrl = null,
                    htmlUrl = "https://github.com/octocat/hello/actions/runs/9002/job/102",
                    app = GitHubCheckRunAppDto(slug = "github-actions"),
                ),
                GitHubCheckRunDto(
                    id = 3L,
                    name = "Missing URLs",
                    status = "completed",
                    conclusion = "failure",
                    detailsUrl = null,
                    htmlUrl = null,
                    app = GitHubCheckRunAppDto(slug = "github-actions"),
                ),
                GitHubCheckRunDto(
                    id = 4L,
                    name = "External CI",
                    status = "completed",
                    conclusion = "failure",
                    detailsUrl = "https://circleci.com/gh/octocat/hello/42",
                    htmlUrl = "https://github.com/octocat/hello/runs/4",
                    app = GitHubCheckRunAppDto(slug = "circleci"),
                ),
            ).toCheckSummary()

        assertEquals(4, summary.runs.size)
        assertEquals(9001L, summary.runs[0].workflowRunId)
        assertEquals(9002L, summary.runs[1].workflowRunId)
        assertNull(summary.runs[2].workflowRunId)
        assertNull(summary.runs[3].workflowRunId)
    }

    @Test
    fun `lockIssue and unlockIssue call endpoints and issue and PR details map locked state`() =
        runBlocking {
            val issueDetail =
                GitHubIssueDto(
                    id = 1L,
                    number = 10,
                    title = "Locked issue",
                    locked = true,
                    activeLockReason = "too heated",
                ).toIssueDetail("octocat", "hello")
            assertTrue(issueDetail.locked)
            assertEquals("too heated", issueDetail.activeLockReason)

            val prDetail =
                GitHubPullRequestDto(
                    id = 2L,
                    nodeId = "PR_node_2",
                    number = 20,
                    title = "Locked PR",
                    locked = true,
                    activeLockReason = "off-topic",
                ).toPullRequestDetail(
                    repoFullName = "octocat/hello",
                    comments = emptyList(),
                    checks = emptyList<GitHubCheckRunDto>().toCheckSummary(),
                )
            assertTrue(prDetail.locked)
            assertEquals("off-topic", prDetail.activeLockReason)
            assertEquals("PR_node_2", prDetail.pullRequestNodeId)

            var capturedLockReq: LockIssueRequestDto? = LockIssueRequestDto("sentinel")
            var unlockCalled = false
            val api =
                fakeApi { method, args ->
                    when (method) {
                        "lockIssue" -> {
                            capturedLockReq = args?.getOrNull(3) as? LockIssueRequestDto
                            Response.success(Unit)
                        }
                        "unlockIssue" -> {
                            unlockCalled = true
                            Response.success(Unit)
                        }
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo = newRepo(api)

            repo.lockIssue("octocat", "hello", 10, lockReason = "resolved").getOrThrow()
            assertEquals("resolved", capturedLockReq?.lockReason)

            repo.lockIssue("octocat", "hello", 10, lockReason = null).getOrThrow()
            assertNull(capturedLockReq)

            repo.unlockIssue("octocat", "hello", 10).getOrThrow()
            assertTrue(unlockCalled)
        }

    @Test
    fun `searchRepoIssuesPaged builds repo-scoped query with filters and parses Link header`() =
        runBlocking {
            assertEquals(
                """repo:octocat/hello is:pr is:open label:"good first issue" author:alice memory leak""",
                buildRepoIssuesSearchQuery(
                    owner = "octocat",
                    repo = "hello",
                    isPullRequest = true,
                    state = "open",
                    query = "memory leak",
                    label = "good first issue",
                    author = "@alice",
                ),
            )
            assertEquals(
                "repo:octocat/hello is:issue is:closed label:bug",
                buildRepoIssuesSearchQuery(
                    owner = "octocat",
                    repo = "hello",
                    isPullRequest = false,
                    state = "closed",
                    query = "   ",
                    label = "bug",
                    author = null,
                ),
            )

            var capturedQuery: String? = null
            var capturedSort: String? = null
            var capturedPerPage: Int? = null
            val api =
                fakeApi { method, args ->
                    when (method) {
                        "searchIssuesPaged" -> {
                            capturedQuery = args?.getOrNull(0) as? String
                            capturedSort = args?.getOrNull(1) as? String
                            capturedPerPage = args?.getOrNull(3) as? Int
                            responseWithLink(
                                body =
                                    GitHubSearchIssuesResponseDto(
                                        totalCount = 50,
                                        items =
                                            listOf(
                                                GitHubSearchIssueItemDto(
                                                    id = 301L,
                                                    number = 44,
                                                    title = "Fix crash",
                                                    state = "open",
                                                    user = GitHubOwnerDto(login = "alice"),
                                                    repositoryUrl = "https://api.github.com/repos/octocat/hello",
                                                ),
                                            ),
                                    ),
                                linkHeader = """<https://api.github.com/search/issues?page=2>; rel="next"""",
                            )
                        }
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo = newRepo(api)
            val result =
                repo
                    .searchRepoIssuesPaged(
                        owner = "octocat",
                        repo = "hello",
                        isPullRequest = false,
                        state = "open",
                        query = "crash",
                        label = "bug",
                        author = "alice",
                        sort = "updated",
                        page = 1,
                    ).getOrThrow()

            assertEquals("repo:octocat/hello is:issue is:open label:bug author:alice crash", capturedQuery)
            assertEquals("updated", capturedSort)
            assertEquals(30, capturedPerPage)
            assertEquals(1, result.items.size)
            assertEquals(44, result.items[0].number)
            assertTrue(result.hasNextPage)
        }

    @Test
    fun `searchRepoIssuesPaged omits type filter when isPullRequest is null and forwards clamped perPage`() =
        runBlocking {
            assertEquals(
                "repo:octocat/hello crash",
                buildRepoIssuesSearchQuery(owner = "octocat", repo = "hello", isPullRequest = null, query = "crash"),
            )
            val capturedCalls = mutableListOf<Pair<String?, Int?>>()
            val items =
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
                                put(
                                    "url",
                                    "https://api.github.com/repos/octocat/hello/pulls/45",
                                )
                            },
                    ),
                )
            val api =
                fakeApi { method, args ->
                    when (method) {
                        "searchIssuesPaged" -> {
                            capturedCalls += (args?.getOrNull(0) as? String) to (args?.getOrNull(3) as? Int)
                            responseWithLink(body = GitHubSearchIssuesResponseDto(totalCount = 2, items = items))
                        }
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo = newRepo(api)
            val results =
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
                    "repo:octocat/hello crash" to 8,
                    "repo:octocat/hello crash" to 1,
                    "repo:octocat/hello crash" to 100,
                ),
                capturedCalls,
            )
            assertEquals(listOf(false, true), results.first().items.map { it.isPullRequest })
        }
}
