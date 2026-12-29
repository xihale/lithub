package com.lithub.android.core.data

import com.lithub.android.core.database.AuthSessionStore
import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.NotificationFlagProjection
import com.lithub.android.core.database.OfflinePendingActionDao
import com.lithub.android.core.database.OfflinePendingActionEntity
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.RepoSummaryProjection
import com.lithub.android.core.database.SavedReplyDao
import com.lithub.android.core.database.SavedReplyEntity
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubIssueCommentDto
import com.lithub.android.core.network.GitHubOAuthApi
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubUserDto
import com.lithub.android.core.network.UnauthorizedEventBus
import dagger.Lazy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.lang.reflect.Proxy
import java.util.Optional

class Phase4WaveAContractTest {
    private class InMemorySavedReplyDao : SavedReplyDao {
        private var nextId = 1L
        private val items = MutableStateFlow<List<SavedReplyEntity>>(emptyList())

        override fun observeAll(): Flow<List<SavedReplyEntity>> = items

        override fun observeCount(): Flow<Int> = items.map { it.size }

        override suspend fun upsert(entity: SavedReplyEntity): Long {
            val id = if (entity.id == 0L) nextId++ else entity.id
            val saved = entity.copy(id = id)
            items.value =
                (items.value.filterNot { it.id == id } + saved)
                    .sortedByDescending { it.updatedAtMs }
            return id
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class InMemoryOfflinePendingActionDao : OfflinePendingActionDao {
        private var nextId = 1L
        private val items = MutableStateFlow<List<OfflinePendingActionEntity>>(emptyList())

        override fun observeAll(): Flow<List<OfflinePendingActionEntity>> = items

        override suspend fun getByStatus(status: String): List<OfflinePendingActionEntity> =
            items.value
                .filter { it.status == status }
                .sortedWith(compareBy<OfflinePendingActionEntity>({ it.createdAtMs }, { it.id }))

        override suspend fun getByAccountLoginsAndStatus(
            accountLogins: List<String>,
            status: String,
        ): List<OfflinePendingActionEntity> {
            val allowed = accountLogins.toSet()
            return items.value
                .filter { it.status == status && it.accountLogin in allowed }
                .sortedWith(compareBy<OfflinePendingActionEntity>({ it.createdAtMs }, { it.id }))
        }

        override suspend fun insert(entity: OfflinePendingActionEntity): Long {
            val id = if (entity.id == 0L) nextId++ else entity.id
            items.value = items.value + entity.copy(id = id)
            return id
        }

        override suspend fun insertAll(entities: List<OfflinePendingActionEntity>): List<Long> {
            if (entities.isEmpty()) return emptyList()
            val inserted =
                entities.map { entity ->
                    val id = if (entity.id == 0L) nextId++ else entity.id
                    entity.copy(id = id)
                }
            items.value = items.value + inserted
            return inserted.map { it.id }
        }

        override suspend fun updateStatus(
            id: Long,
            status: String,
            retryCount: Int,
        ) {
            items.value =
                items.value.map {
                    if (it.id == id) it.copy(status = status, retryCount = retryCount) else it
                }
        }

        override suspend fun updateStatusByIds(
            ids: List<Long>,
            status: String,
            retryCount: Int,
        ) {
            val idSet = ids.toSet()
            items.value =
                items.value.map {
                    if (it.id in idSet) it.copy(status = status, retryCount = retryCount) else it
                }
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            val idSet = ids.toSet()
            items.value = items.value.filterNot { it.id in idSet }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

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
        activeLogin: String? = "octocat",
    ) : UserPreferencesStore {
        override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
        override val cachedUserFlow =
            MutableStateFlow<GitHubUser?>(
                activeLogin?.let { GitHubUser(login = it, name = it, avatarUrl = "") },
            )
        override val accounts = MutableStateFlow<List<StoredAccount>>(emptyList())
        override val activeAccountLogin: StateFlow<String?> = MutableStateFlow(activeLogin)
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)

        override suspend fun setThemeMode(mode: ThemeMode) = Unit

        override suspend fun setCodeTheme(theme: CodeTheme) = Unit

        override suspend fun getAccessToken(): String? = token

        override suspend fun setAccessToken(token: String?) {
            this.token = token
        }

        override suspend fun setOAuthClientId(clientId: String?) = Unit

        override suspend fun setCachedUser(user: GitHubUser?) {
            cachedUserFlow.value = user
        }

        override suspend fun getPendingPkceSession(): PendingPkceSession? = null

        override suspend fun setPendingPkceSession(session: PendingPkceSession?) = Unit

        override suspend fun clearAuthSession() {
            token = null
        }

        var lastHost: String = StoredAccount.DEFAULT_HOST
        var lastApiBaseUrl: String = StoredAccount.DEFAULT_API_BASE_URL
        var lastWebBaseUrl: String = StoredAccount.DEFAULT_WEB_BASE_URL

        override suspend fun addOrUpdateAccount(account: StoredAccount) {
            accounts.value = accounts.value.filterNot { it.login == account.login } + account
        }

        override suspend fun setActiveEndpoint(
            host: String,
            apiBaseUrl: String,
            webBaseUrl: String,
        ) {
            lastHost = host
            lastApiBaseUrl = apiBaseUrl
            lastWebBaseUrl = webBaseUrl
        }
    }

    private fun fakeApi(handler: (methodName: String, args: Array<Any?>?) -> Any?): GitHubApiService =
        Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, args ->
            handler(method.name, args)
        } as GitHubApiService

    private fun fakeOAuthApi(): GitHubOAuthApi =
        Proxy.newProxyInstance(
            GitHubOAuthApi::class.java.classLoader,
            arrayOf(GitHubOAuthApi::class.java),
        ) { _, _, _ -> throw UnsupportedOperationException() } as GitHubOAuthApi

    @Test
    fun `saved replies CRUD persists and deletes cleanly`() =
        runBlocking {
            val savedReplyDao = InMemorySavedReplyDao()
            val repo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakePreferences(),
                    apiService = fakeApi { _, _ -> error("No network expected") },
                    savedReplyDao = savedReplyDao,
                    clock = { 1_700_000_000_000L },
                )

            val id = repo.saveSavedReply(title = "LGTM", body = "Looks good to me!").getOrThrow()
            assertTrue(id > 0L)
            val replies = repo.observeSavedReplies().first()
            assertEquals(1, replies.size)
            assertEquals("LGTM", replies.first().title)
            assertEquals("Looks good to me!", replies.first().body)

            repo.deleteSavedReply(id).getOrThrow()
            assertTrue(repo.observeSavedReplies().first().isEmpty())
        }

    @Test
    fun `offline pending actions replay ISSUE_COMMENT, STAR_REPO, and MARK_NOTIFICATION_READ`() =
        runBlocking {
            val calls = mutableListOf<String>()
            val api =
                fakeApi { methodName, _ ->
                    calls.add(methodName)
                    when (methodName) {
                        "createIssueComment" ->
                            GitHubIssueCommentDto(
                                id = 99L,
                                body = "queued comment",
                                user = GitHubOwnerDto(login = "octocat", avatarUrl = ""),
                                createdAt = "2026-01-01T00:00:00Z",
                            )
                        "starRepository" -> Response.success(Unit)
                        "markNotificationThreadRead" -> Response.success(Unit)
                        else -> error("Unexpected API call: $methodName")
                    }
                }
            val pendingDao = InMemoryOfflinePendingActionDao()
            val repo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = pendingDao,
                    clock = { 1_700_000_000_000L },
                )

            pendingDao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                    targetKey = "acme/app#42",
                    payloadJson = """{"body":"queued comment"}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 1_700_000_000_000L,
                ),
            )
            pendingDao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_STAR_REPO,
                    targetKey = "acme/app",
                    payloadJson = """{"starred":true}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 1_700_000_000_001L,
                ),
            )
            pendingDao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_MARK_NOTIFICATION_READ,
                    targetKey = "thread-777",
                    payloadJson = "{}",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 1_700_000_000_002L,
                ),
            )

            assertEquals(3, repo.observePendingActions().first().size)

            val replayed = repo.replayPendingActions().getOrThrow()
            assertEquals(3, replayed)
            assertTrue(repo.observePendingActions().first().isEmpty())
            assertEquals(listOf("createIssueComment", "starRepository", "markNotificationThreadRead"), calls)
        }

    @Test
    fun `signInWithEnterprisePat normalizes GHES host, validates user, and saves account`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val prefs = FakePreferences(token = null, activeLogin = null)
                val api =
                    fakeApi { methodName, args ->
                        when (methodName) {
                            "getAuthenticatedUser", "getAuthenticatedUserForValidation" -> {
                                if (methodName == "getAuthenticatedUserForValidation") {
                                    assertEquals("https://git.corp.example/api/v3/user", args?.getOrNull(0))
                                    assertEquals("Bearer ghp_ent_token", args?.getOrNull(1))
                                }
                                GitHubUserDto(
                                    login = "ent-user",
                                    name = "Enterprise User",
                                    avatarUrl = "https://git.corp.example/u/1.png",
                                )
                            }
                            else -> error("Unexpected API call: $methodName")
                        }
                    }
                val fakeLitHubRepo =
                    Proxy.newProxyInstance(
                        LitHubRepository::class.java.classLoader,
                        arrayOf(LitHubRepository::class.java),
                    ) { _, method, _ ->
                        when (method.name) {
                            "refreshAll" -> Result.success(Unit)
                            "clearLocalData" -> Unit
                            else -> null
                        }
                    } as LitHubRepository

                val authRepo =
                    DefaultAuthRepository(
                        oauthApi = Lazy { fakeOAuthApi() },
                        apiService = api,
                        preferences = prefs as AuthSessionStore,
                        litHubRepository = fakeLitHubRepo,
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = scope,
                        autoStart = false,
                    )

                // Reject insecure http://
                val badResult = authRepo.signInWithEnterprisePat("http://git.corp.example", "ghp_secret")
                assertTrue(badResult.isFailure)

                // Valid GHES host
                val result = authRepo.signInWithEnterprisePat("https://git.corp.example/", "ghp_ent_token")
                assertTrue(result.isSuccess)
                val session = result.getOrThrow()
                assertEquals("ent-user", session.user.login)
                assertEquals("git.corp.example", session.host)
                assertEquals("https://git.corp.example/api/v3/", session.apiBaseUrl)
                assertEquals("https://git.corp.example/", session.webBaseUrl)
                assertEquals("git.corp.example", prefs.lastHost)
                assertEquals("https://git.corp.example/api/v3/", prefs.lastApiBaseUrl)
                assertTrue(authRepo.authState.value is AuthState.SignedIn)
                assertEquals(1, prefs.accounts.value.size)
                assertEquals(
                    "git.corp.example",
                    prefs.accounts.value
                        .first()
                        .host,
                )
            } finally {
                scope.cancel()
            }
        }
}
