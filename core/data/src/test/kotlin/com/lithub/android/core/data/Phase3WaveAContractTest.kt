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
import com.lithub.android.core.network.GitHubCommitAuthorDto
import com.lithub.android.core.network.GitHubCommitCommentDto
import com.lithub.android.core.network.GitHubCommitDto
import com.lithub.android.core.network.GitHubCommitInnerDto
import com.lithub.android.core.network.GitHubContentItemDto
import com.lithub.android.core.network.GitHubContributorDto
import com.lithub.android.core.network.GitHubCreateCommentRequestDto
import com.lithub.android.core.network.GitHubCreateCommitCommentRequestDto
import com.lithub.android.core.network.GitHubCreateGistRequestDto
import com.lithub.android.core.network.GitHubCreateGitRefRequestDto
import com.lithub.android.core.network.GitHubCreateReleaseRequestDto
import com.lithub.android.core.network.GitHubDeleteFileRequestDto
import com.lithub.android.core.network.GitHubDependabotAdvisoryDto
import com.lithub.android.core.network.GitHubDependabotAlertDto
import com.lithub.android.core.network.GitHubDependabotDependencyDto
import com.lithub.android.core.network.GitHubDependabotFirstPatchedVersionDto
import com.lithub.android.core.network.GitHubDependabotPackageDto
import com.lithub.android.core.network.GitHubDependabotVulnerabilityDto
import com.lithub.android.core.network.GitHubFileCommitResultDto
import com.lithub.android.core.network.GitHubGenerateReleaseNotesRequestDto
import com.lithub.android.core.network.GitHubGeneratedReleaseNotesDto
import com.lithub.android.core.network.GitHubGistCommentDto
import com.lithub.android.core.network.GitHubGistDto
import com.lithub.android.core.network.GitHubGistFileDto
import com.lithub.android.core.network.GitHubGitRefDto
import com.lithub.android.core.network.GitHubGitRefObjectDto
import com.lithub.android.core.network.GitHubGitTreeEntryDto
import com.lithub.android.core.network.GitHubGitTreeResponseDto
import com.lithub.android.core.network.GitHubOAuthApi
import com.lithub.android.core.network.GitHubOrgTeamDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubReleaseDto
import com.lithub.android.core.network.GitHubReplaceTopicsRequestDto
import com.lithub.android.core.network.GitHubTopicsResponseDto
import com.lithub.android.core.network.GitHubUpdateGistRequestDto
import com.lithub.android.core.network.GitHubUpdateReleaseRequestDto
import com.lithub.android.core.network.GitHubUpsertFileRequestDto
import com.lithub.android.core.network.GitHubWorkflowArtifactDto
import com.lithub.android.core.network.GitHubWorkflowArtifactsResponseDto
import com.lithub.android.core.network.GraphQlRequestDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.lang.reflect.Proxy
import java.nio.charset.StandardCharsets
import java.util.Base64

class Phase3WaveAContractTest {
    private class InMemoryRepoDao : RepoDao {
        private val state = MutableStateFlow<List<RepoEntity>>(emptyList())

        override fun observeAll(): Flow<List<RepoEntity>> = state

        override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> =
            kotlinx.coroutines.flow.flow { state.collect { list -> emit(list.map { it.toSummaryProjection() }) } }

        override fun observeCount(): Flow<Int> = kotlinx.coroutines.flow.flow { state.collect { emit(it.size) } }

        override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> =
            kotlinx.coroutines.flow.flow {
                state.collect { list -> emit(list.take(limit).map { it.toSummaryProjection() }) }
            }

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

        override fun observeUnreadCount(): Flow<Int> =
            kotlinx.coroutines.flow.flow { state.collect { list -> emit(list.count { it.isUnread && !it.isDone }) } }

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
        okHttpClient: OkHttpClient? = null,
    ) = DefaultLitHubRepository(
        repoDao = InMemoryRepoDao(),
        notificationDao = InMemoryNotificationDao(),
        preferences = FakePreferences(token = token),
        apiService = api,
        okHttpClient = okHttpClient,
    )

    @Test
    fun `oauth default scope includes phase 3 scopes`() {
        assertEquals(
            "repo user notifications gist read:org write:discussion",
            GitHubOAuthApi.DEFAULT_OAUTH_SCOPE,
        )
    }

    @Test
    fun `discussions graphql categories, list, detail, create, comment and answer mutations work`() =
        runBlocking {
            val capturedQueries = mutableListOf<GraphQlRequestDto>()
            val api =
                fakeApi { methodName, args ->
                    assertEquals("executeGraphQl", methodName)
                    val req = args!![0] as GraphQlRequestDto
                    capturedQueries.add(req)
                    val payload =
                        when {
                            req.query.contains("discussionCategories") ->
                                """
                                {
                                  "data": {
                                    "repository": {
                                      "discussionCategories": {
                                        "nodes": [
                                          {
                                            "id": "DIC_1",
                                            "name": "Q&A",
                                            "emoji": ":pray:",
                                            "description": "Ask the community",
                                            "isAnswerable": true
                                          }
                                        ]
                                      }
                                    }
                                  }
                                }
                                """.trimIndent()
                            req.query.contains("discussions(first:") ->
                                """
                                {
                                  "data": {
                                    "repository": {
                                      "discussions": {
                                        "nodes": [
                                          {
                                            "id": "D_1",
                                            "number": 42,
                                            "title": "How to configure Compose?",
                                            "createdAt": "2026-01-01T00:00:00Z",
                                            "updatedAt": "2026-01-02T00:00:00Z",
                                            "upvoteCount": 7,
                                            "isAnswered": true,
                                            "author": { "login": "alice", "avatarUrl": "https://avatars.example/alice" },
                                            "category": { "name": "Q&A", "emoji": ":pray:" },
                                            "comments": { "totalCount": 3 }
                                          }
                                        ]
                                      }
                                    }
                                  }
                                }
                                """.trimIndent()
                            req.query.contains("discussion(number:") ->
                                """
                                {
                                  "data": {
                                    "repository": {
                                      "discussion": {
                                        "id": "D_1",
                                        "number": 42,
                                        "title": "How to configure Compose?",
                                        "body": "Body text",
                                        "url": "https://github.com/octo/repo/discussions/42",
                                        "createdAt": "2026-01-01T00:00:00Z",
                                        "updatedAt": "2026-01-02T00:00:00Z",
                                        "upvoteCount": 7,
                                        "isAnswered": true,
                                        "author": { "login": "alice", "avatarUrl": "https://avatars.example/alice" },
                                        "category": { "name": "Q&A", "emoji": ":pray:" },
                                        "comments": {
                                          "totalCount": 1,
                                          "nodes": [
                                            {
                                              "id": "DC_1",
                                              "body": "Use BOM",
                                              "createdAt": "2026-01-02T00:00:00Z",
                                              "isAnswer": true,
                                              "upvoteCount": 4,
                                              "author": { "login": "bob", "avatarUrl": "https://avatars.example/bob" },
                                              "replies": {
                                                "nodes": [
                                                  {
                                                    "id": "DC_2",
                                                    "body": "Thanks!",
                                                    "createdAt": "2026-01-03T00:00:00Z",
                                                    "isAnswer": false,
                                                    "upvoteCount": 1,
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
                                """.trimIndent()
                            req.query.contains("createDiscussion") ->
                                """
                                {
                                  "data": {
                                    "createDiscussion": {
                                      "discussion": {
                                        "id": "D_99",
                                        "number": 99,
                                        "title": "New topic",
                                        "createdAt": "2026-01-05T00:00:00Z",
                                        "updatedAt": "2026-01-05T00:00:00Z",
                                        "upvoteCount": 1,
                                        "isAnswered": false,
                                        "author": { "login": "alice", "avatarUrl": "https://avatars.example/alice" },
                                        "category": { "name": "Q&A", "emoji": ":pray:" },
                                        "comments": { "totalCount": 0 }
                                      }
                                    }
                                  }
                                }
                                """.trimIndent()
                            req.query.contains("addDiscussionComment") ->
                                """
                                {
                                  "data": {
                                    "addDiscussionComment": {
                                      "comment": {
                                        "id": "DC_5",
                                        "body": "Reply body",
                                        "createdAt": "2026-01-05T01:00:00Z",
                                        "isAnswer": false,
                                        "upvoteCount": 0,
                                        "author": { "login": "bob", "avatarUrl": "https://avatars.example/bob" }
                                      }
                                    }
                                  }
                                }
                                """.trimIndent()
                            req.query.contains("markDiscussionCommentAsAnswer") ->
                                """
                                { "data": { "markDiscussionCommentAsAnswer": { "discussion": { "id": "D_1" } } } }
                                """.trimIndent()
                            req.query.contains("unmarkDiscussionCommentAsAnswer") ->
                                """
                                { "data": { "unmarkDiscussionCommentAsAnswer": { "discussion": { "id": "D_1" } } } }
                                """.trimIndent()
                            else ->
                                """
                                { "data": { "repository": { "id": "R_repo123" } } }
                                """.trimIndent()
                        }
                    Json.parseToJsonElement(payload) as JsonObject
                }

            val repo = newRepo(api)
            val categories = repo.getRepoDiscussionCategories("octo", "repo").getOrThrow()
            assertEquals(1, categories.size)
            assertEquals("DIC_1", categories[0].id)
            assertTrue(categories[0].isAnswerable)

            val discussionsPage =
                repo.getRepoDiscussions("octo", "repo", categoryId = "DIC_1", pageSize = 20).getOrThrow()
            assertEquals(1, discussionsPage.items.size)
            assertEquals(42, discussionsPage.items[0].number)
            assertTrue(discussionsPage.items[0].isAnswered)

            val detail = repo.getDiscussionDetail("octo", "repo", 42).getOrThrow()
            assertEquals("Body text", detail.body)
            assertEquals(1, detail.comments.size)
            assertEquals(1, detail.comments[0].replies.size)
            assertEquals("Thanks!", detail.comments[0].replies[0].body)

            val created = repo.createDiscussion("octo", "repo", "DIC_1", "New topic", "Hello").getOrThrow()
            assertEquals(99, created.number)

            val comment = repo.addDiscussionComment("D_1", "Reply body", replyToId = "DC_1").getOrThrow()
            assertEquals("DC_5", comment.id)

            assertTrue(repo.markDiscussionCommentAsAnswer("DC_1", isAnswer = true).isSuccess)
            assertTrue(repo.markDiscussionCommentAsAnswer("DC_1", isAnswer = false).isSuccess)
            assertTrue(capturedQueries.any { it.query.contains("unmarkDiscussionCommentAsAnswer") })
        }

    @Test
    fun `file tree, base64 upsert, file delete and branch create-delete work`() =
        runBlocking {
            var capturedUpsert: GitHubUpsertFileRequestDto? = null
            var capturedDelete: GitHubDeleteFileRequestDto? = null
            var capturedRefCreate: GitHubCreateGitRefRequestDto? = null
            var deletedBranch: String? = null

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoGitTree" ->
                            GitHubGitTreeResponseDto(
                                sha = "tree_sha",
                                tree =
                                    listOf(
                                        GitHubGitTreeEntryDto(path = "src", type = "tree"),
                                        GitHubGitTreeEntryDto(path = "src/Z.kt", type = "blob"),
                                        GitHubGitTreeEntryDto(path = "README.md", type = "blob"),
                                    ),
                            )
                        "getRepoFileContent" ->
                            GitHubContentItemDto(
                                name = "notes.md",
                                path = "docs/notes.md",
                                sha = "raw_blob_sha_1",
                                size = 16L,
                                encoding = "base64",
                                content =
                                    Base64.getEncoder().encodeToString(
                                        "line1\r\nline2\r\n".toByteArray(StandardCharsets.UTF_8),
                                    ),
                            )
                        "upsertRepoFile" -> {
                            capturedUpsert = args!![3] as GitHubUpsertFileRequestDto
                            GitHubFileCommitResultDto(
                                content = GitHubContentItemDto(sha = "blob_sha_2"),
                                commit = GitHubCommitDto(sha = "commit_sha_2"),
                            )
                        }
                        "deleteRepoFile" -> {
                            capturedDelete = args!![3] as GitHubDeleteFileRequestDto
                            Response.success(Unit)
                        }
                        "getGitBranchRef" ->
                            GitHubGitRefDto(
                                ref = "refs/heads/main",
                                obj = GitHubGitRefObjectDto(sha = "abc1234", type = "commit"),
                            )
                        "createGitRef" -> {
                            capturedRefCreate = args!![2] as GitHubCreateGitRefRequestDto
                            GitHubGitRefDto(ref = capturedRefCreate.ref, obj = GitHubGitRefObjectDto(sha = "abc1234"))
                        }
                        "deleteGitBranchRef" -> {
                            deletedBranch = args!![2] as String
                            Response.success(Unit)
                        }
                        else -> error("Unexpected method $methodName")
                    }
                }

            val repo = newRepo(api)
            val tree = repo.getRepoFileTree("octo", "repo", "main").getOrThrow()
            assertEquals(listOf("README.md", "src/Z.kt"), tree)

            val rawFile = repo.getRawRepoFileContent("octo", "repo", "/docs/notes.md", "main").getOrThrow()
            assertEquals("docs/notes.md", rawFile.path)
            assertEquals("raw_blob_sha_1", rawFile.sha)
            assertEquals("line1\r\nline2\r\n", rawFile.contentUtf8)

            val commitSha =
                repo
                    .upsertRepoFile(
                        owner = "octo",
                        repo = "repo",
                        path = "/docs/notes.md",
                        contentUtf8 = "Hello 世界\n",
                        commitMessage = "Add notes",
                        branch = "main",
                        sha = "old_sha",
                    ).getOrThrow()
            assertEquals("commit_sha_2", commitSha)
            val decoded = String(Base64.getDecoder().decode(capturedUpsert!!.content), StandardCharsets.UTF_8)
            assertEquals("Hello 世界\n", decoded)
            assertEquals("old_sha", capturedUpsert.sha)

            assertTrue(
                repo.deleteRepoFile("octo", "repo", "docs/notes.md", "Remove notes", "main", "blob_sha_2").isSuccess,
            )
            assertEquals("blob_sha_2", capturedDelete!!.sha)

            assertTrue(repo.createBranch("octo", "repo", "feat/phase3", "main").isSuccess)
            assertEquals("refs/heads/feat/phase3", capturedRefCreate!!.ref)
            assertEquals("abc1234", capturedRefCreate.sha)

            assertTrue(repo.deleteBranch("octo", "repo", "feat/phase3").isSuccess)
            assertEquals("feat/phase3", deletedBranch)
        }

    @Test
    fun `file commits, commit comments and gist crud-comments work`() =
        runBlocking {
            var capturedCommitPath: String? = null
            var capturedCreateCommitComment: GitHubCreateCommitCommentRequestDto? = null
            var capturedCreateGist: GitHubCreateGistRequestDto? = null
            var capturedUpdateGist: GitHubUpdateGistRequestDto? = null

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoCommitsPaged" -> {
                            capturedCommitPath = args!![5] as String?
                            responseWithLink(
                                listOf(
                                    GitHubCommitDto(
                                        sha = "1234567890abcdef",
                                        commit =
                                            GitHubCommitInnerDto(
                                                message = "feat: edit file",
                                                author =
                                                    GitHubCommitAuthorDto(
                                                        name = "Alice",
                                                        date = "2026-01-01T00:00:00Z",
                                                    ),
                                            ),
                                    ),
                                ),
                            )
                        }
                        "getCommitComments" ->
                            listOf(
                                GitHubCommitCommentDto(
                                    id = 11L,
                                    user = GitHubOwnerDto(login = "bob", avatarUrl = "https://avatars.example/bob"),
                                    body = "Nice commit",
                                    path = "README.md",
                                    line = 12,
                                    createdAt = "2026-01-02T00:00:00Z",
                                ),
                            )
                        "createCommitComment" -> {
                            capturedCreateCommitComment = args!![3] as GitHubCreateCommitCommentRequestDto
                            GitHubCommitCommentDto(
                                id = 12L,
                                user = GitHubOwnerDto(login = "alice"),
                                body = capturedCreateCommitComment.body,
                                path = capturedCreateCommitComment.path,
                                line = capturedCreateCommitComment.line,
                            )
                        }
                        "createGist" -> {
                            capturedCreateGist = args!![0] as GitHubCreateGistRequestDto
                            GitHubGistDto(
                                id = "gist_1",
                                description = capturedCreateGist.description,
                                public = capturedCreateGist.public,
                                files =
                                    mapOf(
                                        "a.kt" to GitHubGistFileDto(filename = "a.kt", content = "fun main() {}"),
                                    ),
                            )
                        }
                        "updateGist" -> {
                            capturedUpdateGist = args!![1] as GitHubUpdateGistRequestDto
                            GitHubGistDto(id = "gist_1", description = capturedUpdateGist.description)
                        }
                        "deleteGist" -> Response.success(Unit)
                        "getGistComments" ->
                            Response.success(
                                listOf(
                                    GitHubGistCommentDto(
                                        id = 55L,
                                        user = GitHubOwnerDto(login = "carol"),
                                        body = "Handy snippet",
                                    ),
                                ),
                            )
                        "createGistComment" -> {
                            val req = args!![1] as GitHubCreateCommentRequestDto
                            GitHubGistCommentDto(id = 56L, user = GitHubOwnerDto(login = "alice"), body = req.body)
                        }
                        else -> error("Unexpected method $methodName")
                    }
                }

            val repo = newRepo(api)
            val commits =
                repo
                    .getRepoFileCommitsPaged(
                        "octo",
                        "repo",
                        "src/Main.kt",
                        ref = "main",
                        page = 1,
                    ).getOrThrow()
            assertEquals("src/Main.kt", capturedCommitPath)
            assertEquals(1, commits.items.size)

            val commitComments = repo.getCommitComments("octo", "repo", "1234567").getOrThrow()
            assertEquals(1, commitComments.size)
            assertEquals(12, commitComments[0].line)

            val addedComment =
                repo.addCommitComment("octo", "repo", "1234567", "LGTM", path = "README.md", line = 5).getOrThrow()
            assertEquals(12L, addedComment.id)
            assertEquals(5, addedComment.line)

            val createdGist =
                repo
                    .createGist(
                        "My snippet",
                        mapOf("a.kt" to "fun main() {}"),
                        isPublic = true,
                    ).getOrThrow()
            assertEquals("gist_1", createdGist.id)
            assertTrue(createdGist.isPublic)

            val updatedGist =
                repo.updateGist("gist_1", "Updated", mapOf("a.kt" to "val x = 1", "old.kt" to null)).getOrThrow()
            assertEquals("Updated", updatedGist.description)
            assertNull(capturedUpdateGist!!.files["old.kt"])
            // Verify null file deletion serializes as JSON null for GitHub API
            val serializedUpdate = Json.encodeToString(capturedUpdateGist)
            assertTrue(serializedUpdate.contains("\"old.kt\":null"))

            assertTrue(repo.deleteGist("gist_1").isSuccess)
            assertEquals(
                1,
                repo
                    .getGistComments("gist_1")
                    .getOrThrow()
                    .items.size,
            )
            assertEquals("Thanks", repo.addGistComment("gist_1", "Thanks").getOrThrow().body)
        }

    @Test
    fun `star lists write, org members and org teams work`() =
        runBlocking {
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "executeGraphQl" -> {
                            val req = args!![0] as GraphQlRequestDto
                            val payload =
                                when {
                                    req.query.contains("createUserList") ->
                                        """
                                        {
                                          "data": {
                                            "createUserList": {
                                              "list": {
                                                "id": "UL_1",
                                                "name": "Android",
                                                "description": "Libs",
                                                "isPrivate": false
                                              }
                                            }
                                          }
                                        }
                                        """.trimIndent()
                                    req.query.contains("deleteUserList") ->
                                        """
                                        { "data": { "deleteUserList": { "user": { "id": "U_1" } } } }
                                        """.trimIndent()
                                    req.query.contains("updateUserListsForItem") ->
                                        """
                                        { "data": { "updateUserListsForItem": { "lists": [{ "id": "UL_1" }] } } }
                                        """.trimIndent()
                                    else ->
                                        """
                                        { "data": { "repository": { "id": "R_123" } } }
                                        """.trimIndent()
                                }
                            Json.parseToJsonElement(payload) as JsonObject
                        }
                        "getOrgMembersPaged" ->
                            responseWithLink(
                                listOf(GitHubOwnerDto(login = "alice", avatarUrl = "https://avatars.example/alice")),
                            )
                        "getOrgTeams" ->
                            listOf(
                                GitHubOrgTeamDto(
                                    id = 10L,
                                    name = "Mobile",
                                    slug = "mobile",
                                    description = "Android & iOS",
                                    membersCount = 8,
                                    reposCount = 12,
                                    privacy = "closed",
                                ),
                            )
                        else -> error("Unexpected method $methodName")
                    }
                }

            val repo = newRepo(api)
            val createdList = repo.createStarList("Android", "Libs").getOrThrow()
            assertEquals("UL_1", createdList.id)
            assertTrue(repo.deleteStarList("UL_1").isSuccess)
            assertEquals(listOf("UL_1"), repo.updateRepoStarLists("octo", "repo", listOf("UL_1")).getOrThrow())

            val members = repo.getOrgMembersPaged("octo-org", page = 1).getOrThrow()
            assertEquals(listOf("alice"), members.items.map { it.login })

            val teams = repo.getOrgTeams("octo-org").getOrThrow()
            assertEquals(1, teams.size)
            assertEquals("mobile", teams[0].slug)
        }

    @Test
    fun `contributors, topics, release crud, workflow artifacts, 302 artifact redirect and dependabot alerts work`() =
        runBlocking {
            var capturedTopics: List<String>? = null
            var capturedCreateRelease: GitHubCreateReleaseRequestDto? = null
            var capturedUpdateRelease: GitHubUpdateReleaseRequestDto? = null

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoContributorStats" ->
                            listOf(
                                GitHubContributorDto(
                                    login =
                                        "alice",
                                    avatarUrl =
                                        "https://avatars.example/a",
                                    contributions = 120,
                                    htmlUrl = "https://github.com/alice",
                                ),
                            )
                        "replaceRepoTopics" -> {
                            val req = args!![2] as GitHubReplaceTopicsRequestDto
                            capturedTopics = req.names
                            GitHubTopicsResponseDto(names = req.names)
                        }
                        "createRelease" -> {
                            capturedCreateRelease = args!![2] as GitHubCreateReleaseRequestDto
                            GitHubReleaseDto(
                                id =
                                700L,
                                tagName =
                                    capturedCreateRelease.tagName,
                                name =
                                    capturedCreateRelease.name,
                                body = capturedCreateRelease.body,
                            )
                        }
                        "updateRelease" -> {
                            capturedUpdateRelease = args!![3] as GitHubUpdateReleaseRequestDto
                            GitHubReleaseDto(
                                id =
                                700L,
                                tagName = "v1.0.1",
                                name = "Release 1.0.1",
                                body = "Updated",
                                prerelease = true,
                            )
                        }
                        "deleteRelease" -> Response.success(Unit)
                        "generateReleaseNotes" -> {
                            val req = args!![2] as GitHubGenerateReleaseNotesRequestDto
                            GitHubGeneratedReleaseNotesDto(name = req.tagName, body = "## What's Changed\n* Fix bug")
                        }
                        "getWorkflowRunArtifacts" ->
                            GitHubWorkflowArtifactsResponseDto(
                                totalCount = 1,
                                artifacts =
                                    listOf(
                                        GitHubWorkflowArtifactDto(
                                            id = 9001L,
                                            name = "app-debug-apk",
                                            sizeInBytes = 4_200_000L,
                                            expired = false,
                                            createdAt = "2026-01-01T00:00:00Z",
                                            archiveDownloadUrl =
                                                "https://api.github.com/repos/octo/repo/actions/artifacts/9001/zip",
                                        ),
                                    ),
                            )
                        "getDependabotAlerts" ->
                            Response.success(
                                listOf(
                                    GitHubDependabotAlertDto(
                                        number = 7,
                                        state = "open",
                                        dependency =
                                            GitHubDependabotDependencyDto(
                                                pkg =
                                                    GitHubDependabotPackageDto(
                                                        ecosystem = "maven",
                                                        name = "com.squareup.okhttp3:okhttp",
                                                    ),
                                            ),
                                        securityAdvisory =
                                            GitHubDependabotAdvisoryDto(
                                                summary = "Header parsing issue",
                                                severity = "high",
                                            ),
                                        securityVulnerability =
                                            GitHubDependabotVulnerabilityDto(
                                                severity = "high",
                                                vulnerableVersionRange = "< 4.12.0",
                                                firstPatchedVersion =
                                                    GitHubDependabotFirstPatchedVersionDto(
                                                        identifier = "4.12.0",
                                                    ),
                                            ),
                                        htmlUrl = "https://github.com/octo/repo/security/dependabot/7",
                                    ),
                                ),
                            )
                        else -> error("Unexpected method $methodName")
                    }
                }

            // Mock OkHttpClient returning 302 Location without following redirect
            val redirectLocation = "https://pipelines.actions.githubusercontent.com/signed-zip?sig=xyz"
            val mockOkHttp =
                OkHttpClient
                    .Builder()
                    .addInterceptor(
                        Interceptor { chain ->
                            val req = chain.request()
                            okhttp3.Response
                                .Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(302)
                                .message("Found")
                                .header("Location", redirectLocation)
                                .body("".toResponseBody("text/plain".toMediaType()))
                                .build()
                        },
                    ).build()

            val repo = newRepo(api, okHttpClient = mockOkHttp)

            val contributors = repo.getRepoContributorStats("octo", "repo").getOrThrow()
            assertEquals(1, contributors.size)
            assertEquals(120, contributors[0].contributions)

            val topics = repo.updateRepoTopics("octo", "repo", listOf(" Android ", "kotlin", "android")).getOrThrow()
            assertEquals(listOf("android", "kotlin"), topics)
            assertEquals(listOf("android", "kotlin"), capturedTopics)

            val createdRelease = repo.createRelease("octo", "repo", "v1.0.0", "Release 1.0", "Notes").getOrThrow()
            assertEquals("700", createdRelease.id)
            assertEquals("v1.0.0", createdRelease.tagName)

            val updatedRelease =
                repo
                    .updateRelease(
                        "octo",
                        "repo",
                        700L,
                        "v1.0.1",
                        "Release 1.0.1",
                        "Updated",
                        draft =
                        false,
                        prerelease = true,
                    ).getOrThrow()
            assertTrue(updatedRelease.isPrerelease)
            assertEquals(true, capturedUpdateRelease!!.prerelease)

            assertTrue(repo.deleteRelease("octo", "repo", 700L).isSuccess)
            assertEquals(
                "## What's Changed\n* Fix bug",
                repo.generateReleaseNotes("octo", "repo", "v1.0.1").getOrThrow(),
            )

            val artifacts = repo.getWorkflowRunArtifacts("octo", "repo", 500L).getOrThrow()
            assertEquals(1, artifacts.size)
            assertEquals("app-debug-apk", artifacts[0].name)
            assertFalse(artifacts[0].expired)

            val resolvedUrl = repo.resolveArtifactDownloadUrl("octo", "repo", 9001L).getOrThrow()
            assertEquals(redirectLocation, resolvedUrl)

            val alertsPage = repo.getDependabotAlerts("octo", "repo").getOrThrow()
            assertEquals(1, alertsPage.items.size)
            assertEquals("high", alertsPage.items[0].severity)
            assertEquals("com.squareup.okhttp3:okhttp", alertsPage.items[0].packageName)
            assertEquals("4.12.0", alertsPage.items[0].patchedVersion)
        }
}
