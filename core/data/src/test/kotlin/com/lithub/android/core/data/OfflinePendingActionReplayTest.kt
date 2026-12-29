package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.NotificationFlagProjection
import com.lithub.android.core.database.OfflinePendingActionDao
import com.lithub.android.core.database.OfflinePendingActionEntity
import com.lithub.android.core.database.OfflinePendingActionStatusUpdate
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.RepoSummaryProjection
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubCreateCommentRequestDto
import com.lithub.android.core.network.GitHubIssueCommentDto
import com.lithub.android.core.network.GitHubOwnerDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.measureTimeMillis

class OfflinePendingActionReplayTest {
    private class RecordingOfflinePendingActionDao : OfflinePendingActionDao {
        private var nextId = 1L
        val items = MutableStateFlow<List<OfflinePendingActionEntity>>(emptyList())

        var getByStatusCalls = 0
        var getByAccountLoginsCalls = 0
        var lastQueriedAccountLogins: List<String> = emptyList()
        var singleRowInsertCalls = 0
        var batchInsertCalls = 0
        var singleRowDeleteCalls = 0
        var singleRowUpdateCalls = 0
        var reconcileCalls = 0
        var batchDeleteCalls = 0
        var batchUpdateCalls = 0

        override fun observeAll(): Flow<List<OfflinePendingActionEntity>> = items

        override suspend fun getByStatus(status: String): List<OfflinePendingActionEntity> {
            getByStatusCalls++
            return items.value
                .filter { it.status == status }
                .sortedWith(compareBy<OfflinePendingActionEntity>({ it.createdAtMs }, { it.id }))
        }

        override suspend fun getByAccountLoginsAndStatus(
            accountLogins: List<String>,
            status: String,
        ): List<OfflinePendingActionEntity> {
            getByAccountLoginsCalls++
            lastQueriedAccountLogins = accountLogins
            val allowed = accountLogins.toSet()
            return items.value
                .filter { it.status == status && it.accountLogin in allowed }
                .sortedWith(compareBy<OfflinePendingActionEntity>({ it.createdAtMs }, { it.id }))
        }

        override suspend fun insert(entity: OfflinePendingActionEntity): Long {
            singleRowInsertCalls++
            val id = if (entity.id == 0L) nextId++ else entity.id
            items.value = items.value + entity.copy(id = id)
            return id
        }

        override suspend fun insertAll(entities: List<OfflinePendingActionEntity>): List<Long> {
            batchInsertCalls++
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
            singleRowUpdateCalls++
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
            batchUpdateCalls++
            val idSet = ids.toSet()
            items.value =
                items.value.map {
                    if (it.id in idSet) it.copy(status = status, retryCount = retryCount) else it
                }
        }

        override suspend fun deleteById(id: Long) {
            singleRowDeleteCalls++
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            batchDeleteCalls++
            val idSet = ids.toSet()
            items.value = items.value.filterNot { it.id in idSet }
        }

        override suspend fun reconcileReplayResults(
            deleteIds: List<Long>,
            statusUpdates: List<OfflinePendingActionStatusUpdate>,
        ) {
            reconcileCalls++
            super.reconcileReplayResults(deleteIds, statusUpdates)
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class StubRepoDao : RepoDao {
        val state = MutableStateFlow<List<RepoEntity>>(emptyList())

        override fun observeAll(): Flow<List<RepoEntity>> = state

        override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> =
            state.map { list -> list.map { it.toSummaryProjection() } }

        override fun observeCount(): Flow<Int> = state.map { it.size }

        override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> =
            state.map { list ->
                list
                    .sortedWith(compareByDescending<RepoEntity> { it.isPinned }.thenByDescending { it.starsCount })
                    .take(limit)
                    .map { it.toSummaryProjection() }
            }

        override fun observeByFullName(
            owner: String,
            name: String,
        ): Flow<RepoEntity?> =
            state.map { list -> list.firstOrNull { it.owner.equals(owner, true) && it.name.equals(name, true) } }

        override suspend fun getAllOnce(): List<RepoEntity> = state.value

        override suspend fun getByFullName(
            owner: String,
            name: String,
        ): RepoEntity? = state.value.firstOrNull { it.owner.equals(owner, true) && it.name.equals(name, true) }

        override suspend fun upsertAll(repos: List<RepoEntity>) {
            state.value = repos
        }

        override suspend fun toggleStar(repoId: String) {
            state.value =
                state.value.map { repo ->
                    if (repo.id == repoId) {
                        val nextStarred = !repo.isStarred
                        repo.copy(
                            isStarred = nextStarred,
                            starsCount = (repo.starsCount + if (nextStarred) 1 else -1).coerceAtLeast(0),
                        )
                    } else {
                        repo
                    }
                }
        }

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

    private class StubNotificationDao : NotificationDao {
        val state = MutableStateFlow<List<NotificationEntity>>(emptyList())

        override fun observeAll(): Flow<List<NotificationEntity>> = state

        override fun observeUnreadCount(): Flow<Int> = state.map { list -> list.count { !it.isDone && it.isUnread } }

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

        override suspend fun markRead(id: String) {
            state.value = state.value.map { if (it.id == id) it.copy(isUnread = false) else it }
        }

        override suspend fun markUnread(id: String) {
            state.value = state.value.map { if (it.id == id) it.copy(isUnread = true) else it }
        }

        override suspend fun markDoneIds(ids: List<String>) = Unit

        override suspend fun markReadIds(ids: List<String>) {
            val idSet = ids.toSet()
            state.value = state.value.map { if (it.id in idSet) it.copy(isUnread = false) else it }
        }

        override suspend fun markUnreadIds(ids: List<String>) {
            val idSet = ids.toSet()
            state.value = state.value.map { if (it.id in idSet) it.copy(isUnread = true) else it }
        }

        override suspend fun toggleSavedIds(ids: List<String>) = Unit

        override suspend fun markAllRead() = Unit

        override suspend fun count(): Int = state.value.size

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class RecordingSyncTrigger(
        private val onTrigger: () -> Unit = {},
    ) : OfflineSyncTrigger {
        var triggerCount = 0

        override fun triggerImmediateSync() {
            triggerCount++
            onTrigger()
        }
    }

    private fun httpException(code: Int): HttpException {
        val rawResponse =
            okhttp3.Response
                .Builder()
                .request(Request.Builder().url("https://api.github.com/user").build())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("Error $code")
                .body("{}".toResponseBody("application/json".toMediaType()))
                .build()
        return HttpException(Response.error<Any>("{}".toResponseBody("application/json".toMediaType()), rawResponse))
    }

    private class FakePreferences(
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

        override suspend fun getAccessToken(): String? = "ghp_test"

        override suspend fun setAccessToken(token: String?) = Unit

        override suspend fun setOAuthClientId(clientId: String?) = Unit

        override suspend fun setCachedUser(user: GitHubUser?) {
            cachedUserFlow.value = user
        }

        override suspend fun getPendingPkceSession(): PendingPkceSession? = null

        override suspend fun setPendingPkceSession(session: PendingPkceSession?) = Unit

        override suspend fun clearAuthSession() = Unit
    }

    private fun suspendingApi(
        onStarRepo: suspend (owner: String, repo: String) -> Unit = { _, _ -> },
        onUnstarRepo: suspend (owner: String, repo: String) -> Unit = { _, _ -> },
        onCreateIssueComment: suspend (
            owner: String,
            repo: String,
            number: Int,
            body: String,
        ) -> GitHubIssueCommentDto = { _, _, _, body ->
            GitHubIssueCommentDto(
                id = 1L,
                body = body,
                user = GitHubOwnerDto(login = "octocat", avatarUrl = ""),
                createdAt = "2026-01-01T00:00:00Z",
            )
        },
        onMarkNotificationRead: suspend (threadId: String) -> Unit = { },
    ): GitHubApiService {
        val base =
            Proxy.newProxyInstance(
                GitHubApiService::class.java.classLoader,
                arrayOf(GitHubApiService::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected API call: ${method.name}")
            } as GitHubApiService

        return object : GitHubApiService by base {
            override suspend fun starRepository(
                owner: String,
                repo: String,
            ) {
                onStarRepo(owner, repo)
            }

            override suspend fun unstarRepository(
                owner: String,
                repo: String,
            ) {
                onUnstarRepo(owner, repo)
            }

            override suspend fun createIssueComment(
                owner: String,
                repo: String,
                issueNumber: Int,
                request: GitHubCreateCommentRequestDto,
            ): GitHubIssueCommentDto = onCreateIssueComment(owner, repo, issueNumber, request.body)

            override suspend fun markNotificationThreadRead(threadId: String) {
                onMarkNotificationRead(threadId)
            }
        }
    }

    @Test
    fun `distinct targetKeys replay in bounded parallel with one batched write`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val inFlight = AtomicInteger(0)
            val maxInFlight = AtomicInteger(0)
            val perRequestDelayMs = 60L

            val api =
                suspendingApi(
                    onStarRepo = { _, _ ->
                        val current = inFlight.incrementAndGet()
                        maxInFlight.accumulateAndGet(current, ::maxOf)
                        try {
                            delay(perRequestDelayMs)
                        } finally {
                            inFlight.decrementAndGet()
                        }
                    },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    clock = { 1_700_000_000_000L },
                )

            repeat(8) { index ->
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_STAR_REPO,
                        targetKey = "acme/repo-$index",
                        payloadJson = """{"starred":true}""",
                        status = OfflinePendingAction.STATUS_PENDING,
                        retryCount = 0,
                        createdAtMs = 100L + index,
                    ),
                )
            }

            var replayed = 0
            val elapsedMs =
                measureTimeMillis {
                    replayed = repo.replayPendingActions().getOrThrow()
                }

            assertEquals(8, replayed)
            assertTrue(dao.observeAll().first().isEmpty())
            assertTrue(
                "Expected concurrent execution (> 1) but maxInFlight was ${maxInFlight.get()}",
                maxInFlight.get() > 1,
            )
            assertTrue(
                "Expected maxInFlight <= $MAX_CONCURRENT_OFFLINE_ACTION_REPLAYS but was ${maxInFlight.get()}",
                maxInFlight.get() <= MAX_CONCURRENT_OFFLINE_ACTION_REPLAYS,
            )
            // 8 serial requests at 60ms each would take >= 480ms; with 4-way parallelism it takes ~120ms.
            assertTrue(
                "Expected parallel wall-clock latency < 400ms (8 * 60ms serial = 480ms), got ${elapsedMs}ms",
                elapsedMs < 400L,
            )
            assertEquals("Must use indexed account-scoped query", 1, dao.getByAccountLoginsCalls)
            assertEquals("Must not fall back to unscoped getByStatus", 0, dao.getByStatusCalls)
            assertEquals("Must not perform single-row deletes", 0, dao.singleRowDeleteCalls)
            assertEquals("Must not perform single-row updates", 0, dao.singleRowUpdateCalls)
            assertEquals("Must persist all outcomes in one batched reconciliation", 1, dao.reconcileCalls)
        }

    @Test
    fun `same targetKey runs FIFO while unrelated targets run concurrently`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val sameTargetOrder = Collections.synchronizedList(mutableListOf<String>())
            val sameTargetInFlight = AtomicInteger(0)
            val sameTargetMaxOverlap = AtomicInteger(0)
            val unrelatedStarted = CompletableDeferred<Unit>()
            val firstSameTargetStarted = CompletableDeferred<Unit>()

            val api =
                suspendingApi(
                    onCreateIssueComment = { _, repoName, _, body ->
                        if (repoName.equals("shared", ignoreCase = true)) {
                            val active = sameTargetInFlight.incrementAndGet()
                            sameTargetMaxOverlap.accumulateAndGet(active, ::maxOf)
                            if (body == "first") {
                                firstSameTargetStarted.complete(Unit)
                                delay(40L)
                            } else {
                                delay(10L)
                            }
                            sameTargetOrder.add(body)
                            sameTargetInFlight.decrementAndGet()
                        } else {
                            unrelatedStarted.complete(Unit)
                            firstSameTargetStarted.await()
                        }
                        GitHubIssueCommentDto(
                            id = 1L,
                            body = body,
                            user = GitHubOwnerDto(login = "octocat", avatarUrl = ""),
                            createdAt = "2026-01-01T00:00:00Z",
                        )
                    },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                )

            // Three actions on the same normalized targetKey with mixed case/whitespace and tie on createdAtMs.
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                    targetKey = "Acme/Shared#42",
                    payloadJson = """{"body":"first"}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 100L,
                ),
            )
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                    targetKey = " acme/shared#42 ",
                    payloadJson = """{"body":"second"}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 100L,
                ),
            )
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                    targetKey = "acme/shared#42",
                    payloadJson = """{"body":"third"}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 200L,
                ),
            )
            // Unrelated target that should start concurrently with "first".
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                    targetKey = "acme/other#7",
                    payloadJson = """{"body":"other"}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 150L,
                ),
            )

            val replayed = repo.replayPendingActions().getOrThrow()

            assertEquals(4, replayed)
            assertTrue(unrelatedStarted.isCompleted)
            assertEquals(listOf("first", "second", "third"), sameTargetOrder)
            assertEquals("Actions on same targetKey must never overlap", 1, sameTargetMaxOverlap.get())
            assertEquals(1, dao.reconcileCalls)
        }

    @Test
    fun `account scoping includes unscoped rows and falls back to getByStatus`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val replayedRepos = Collections.synchronizedList(mutableListOf<String>())
            val api =
                suspendingApi(
                    onStarRepo = { _, repoName ->
                        replayedRepos.add(repoName)
                    },
                )

            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "OctoCat",
                    actionType = OfflinePendingAction.ACTION_STAR_REPO,
                    targetKey = "acme/mixed-case",
                    payloadJson = """{"starred":true}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 1L,
                ),
            )
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "",
                    actionType = OfflinePendingAction.ACTION_STAR_REPO,
                    targetKey = "acme/unscoped",
                    payloadJson = """{"starred":true}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 2L,
                ),
            )
            val otherAccountId =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "someone-else",
                        actionType = OfflinePendingAction.ACTION_STAR_REPO,
                        targetKey = "acme/other-account",
                        payloadJson = """{"starred":true}""",
                        status = OfflinePendingAction.STATUS_PENDING,
                        retryCount = 0,
                        createdAtMs = 3L,
                    ),
                )

            val signedInRepo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "OctoCat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                )

            val replayedSignedIn = signedInRepo.replayPendingActions().getOrThrow()
            assertEquals(2, replayedSignedIn)
            assertEquals(setOf("mixed-case", "unscoped"), replayedRepos.toSet())
            assertEquals(1, dao.getByAccountLoginsCalls)
            assertEquals(0, dao.getByStatusCalls)
            assertTrue(dao.lastQueriedAccountLogins.contains(""))
            assertEquals(listOf(otherAccountId), dao.items.value.map { it.id })

            // Now replay with no active account -> falls back to getByStatus() and replays remaining row.
            val signedOutRepo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = null),
                    apiService = api,
                    offlinePendingActionDao = dao,
                )
            val replayedSignedOut = signedOutRepo.replayPendingActions().getOrThrow()
            assertEquals(1, replayedSignedOut)
            assertEquals(1, dao.getByStatusCalls)
            assertTrue(dao.items.value.isEmpty())
        }

    @Test
    fun `retry thresholds and STATUS_FAILED persist without skipping same target`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val api =
                suspendingApi(
                    onCreateIssueComment = { _, _, _, body ->
                        when (body) {
                            "fail-retryable", "fail-terminal" -> error("Simulated network failure")
                            else ->
                                GitHubIssueCommentDto(
                                    id = 10L,
                                    body = body,
                                    user = GitHubOwnerDto(login = "octocat", avatarUrl = ""),
                                    createdAt = "2026-01-01T00:00:00Z",
                                )
                        }
                    },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                )

            val retryableId =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                        targetKey = "acme/app#9",
                        payloadJson = """{"body":"fail-retryable"}""",
                        status = OfflinePendingAction.STATUS_PENDING,
                        retryCount = 1,
                        createdAtMs = 10L,
                    ),
                )
            // Subsequent action on the SAME targetKey should still execute and succeed.
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                    targetKey = "acme/app#9",
                    payloadJson = """{"body":"succeed-after-failure"}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 20L,
                ),
            )
            val terminalId =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                        targetKey = "acme/app#10",
                        payloadJson = """{"body":"fail-terminal"}""",
                        status = OfflinePendingAction.STATUS_PENDING,
                        retryCount = 4,
                        createdAtMs = 30L,
                    ),
                )

            val replayed = repo.replayPendingActions().getOrThrow()
            assertEquals(1, replayed)
            assertEquals(0, dao.singleRowDeleteCalls)
            assertEquals(0, dao.singleRowUpdateCalls)
            assertEquals(1, dao.reconcileCalls)

            val remaining = dao.items.value.associateBy { it.id }
            assertEquals(setOf(retryableId, terminalId), remaining.keys)
            assertEquals(OfflinePendingAction.STATUS_PENDING, remaining[retryableId]?.status)
            assertEquals(2, remaining[retryableId]?.retryCount)
            assertEquals(OfflinePendingAction.STATUS_FAILED, remaining[terminalId]?.status)
            assertEquals(5, remaining[terminalId]?.retryCount)
        }

    @Test
    fun `cancellation mid-replay flushes succeeded actions before rethrowing`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val fastDone = CompletableDeferred<Unit>()
            val slowStarted = CompletableDeferred<Unit>()

            val api =
                suspendingApi(
                    onStarRepo = { _, repoName ->
                        if (repoName == "fast") {
                            fastDone.complete(Unit)
                        } else {
                            slowStarted.complete(Unit)
                            delay(10_000L)
                        }
                    },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                )

            val fastId =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_STAR_REPO,
                        targetKey = "acme/fast",
                        payloadJson = """{"starred":true}""",
                        status = OfflinePendingAction.STATUS_PENDING,
                        retryCount = 0,
                        createdAtMs = 1L,
                    ),
                )
            val slowId =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_STAR_REPO,
                        targetKey = "acme/slow",
                        payloadJson = """{"starred":true}""",
                        status = OfflinePendingAction.STATUS_PENDING,
                        retryCount = 0,
                        createdAtMs = 2L,
                    ),
                )

            var caughtCancellation: CancellationException? = null
            val job =
                launch {
                    try {
                        repo.replayPendingActions()
                    } catch (e: CancellationException) {
                        caughtCancellation = e
                        throw e
                    }
                }

            fastDone.await()
            slowStarted.await()
            // Give the fast coroutine a brief moment to record its completed ID before cancellation.
            delay(20L)
            job.cancel()
            job.join()

            assertTrue("Expected CancellationException to propagate", caughtCancellation != null)
            assertEquals(1, dao.reconcileCalls)
            assertEquals(0, dao.singleRowDeleteCalls)
            // Fast action must be deleted so it won't replay twice; slow action remains PENDING.
            assertEquals(listOf(slowId), dao.items.value.map { it.id })
            assertTrue(dao.items.value.none { it.id == fastId })
        }

    @Test
    fun `setRepoStarred coalesces offline toggles and keeps optimistic state`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val repoDao = StubRepoDao()
            val trigger = RecordingSyncTrigger()
            var failNetwork = true
            val starCalls = mutableListOf<String>()
            val unstarCalls = mutableListOf<String>()

            repoDao.upsertAll(
                listOf(
                    RepoEntity(
                        id = "acme/app",
                        owner = "acme",
                        name = "app",
                        description = "",
                        primaryLanguage = "Kotlin",
                        languageColorHex = 0xFFA97BFFL,
                        starsCount = 10,
                        forksCount = 1,
                        openIssuesCount = 0,
                        openPrsCount = 0,
                        defaultBranch = "main",
                        isStarred = false,
                        isPinned = false,
                        isPrivate = false,
                        updatedAtRelative = "now",
                        readmePreview = "",
                    ),
                ),
            )

            val api =
                suspendingApi(
                    onStarRepo = { owner, name ->
                        if (failNetwork) throw UnknownHostException("offline")
                        starCalls += "$owner/$name"
                    },
                    onUnstarRepo = { owner, name ->
                        if (failNetwork) throw UnknownHostException("offline")
                        unstarCalls += "$owner/$name"
                    },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            // Toggle 1: star (offline) -> queued, optimistic local state becomes starred
            val starResult = repo.setRepoStarred("acme", "app", starred = true)
            assertTrue(starResult.isSuccess)
            assertTrue(repoDao.getByFullName("acme", "app")!!.isStarred)
            assertEquals(1, dao.items.value.size)
            assertTrue(
                dao.items.value
                    .single()
                    .payloadJson
                    .contains("\"starred\":true"),
            )
            assertEquals(1, trigger.triggerCount)

            // Toggle 2: unstar (offline) -> coalesces into single row with starred=false
            val unstarResult = repo.setRepoStarred("acme", "app", starred = false)
            assertTrue(unstarResult.isSuccess)
            assertFalse(repoDao.getByFullName("acme", "app")!!.isStarred)
            assertEquals(1, dao.items.value.size)
            assertTrue(
                dao.items.value
                    .single()
                    .payloadJson
                    .contains("\"starred\":false"),
            )
            assertEquals(2, trigger.triggerCount)

            // Now network recovers -> replay executes only unstar once
            failNetwork = false
            val replayed = repo.replayPendingActions().getOrThrow()
            assertEquals(1, replayed)
            assertTrue(starCalls.isEmpty())
            assertEquals(listOf("acme/app"), unstarCalls)
            assertTrue(dao.items.value.isEmpty())
        }

    @Test
    fun `permanent HTTP errors do not enqueue star, read, or comment actions`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val trigger = RecordingSyncTrigger()
            val api =
                suspendingApi(
                    onStarRepo = { _, _ -> throw httpException(403) },
                    onMarkNotificationRead = { _ -> throw httpException(404) },
                    onCreateIssueComment = { _, _, _, _ -> throw httpException(422) },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            assertTrue(repo.setRepoStarred("acme", "app", starred = true).isFailure)
            assertTrue(repo.markNotificationReadResult("notif-1").isFailure)
            assertTrue(repo.postIssueComment("acme", "app", 1, "hello").isFailure)

            assertTrue("Permanent errors must never enqueue offline actions", dao.items.value.isEmpty())
            assertEquals(0, trigger.triggerCount)
        }

    @Test
    fun `markNotificationReadResult and batch enqueue on failure keep read state`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val notificationDao = StubNotificationDao()
            val trigger = RecordingSyncTrigger()
            notificationDao.upsertAll(
                listOf(
                    NotificationEntity(
                        id = "t1",
                        repoFullName = "acme/app",
                        title = "Thread 1",
                        subjectType = "Issue",
                        subjectNumber = 1,
                        reason = "MENTION",
                        authorLogin = "alice",
                        updatedAtRelative = "1m",
                        isUnread = true,
                        isSaved = false,
                        isDone = false,
                        groupSection = "NEW",
                    ),
                    NotificationEntity(
                        id = "t2",
                        repoFullName = "acme/app",
                        title = "Thread 2",
                        subjectType = "Issue",
                        subjectNumber = 2,
                        reason = "MENTION",
                        authorLogin = "bob",
                        updatedAtRelative = "2m",
                        isUnread = true,
                        isSaved = false,
                        isDone = false,
                        groupSection = "NEW",
                    ),
                ),
            )
            val api =
                suspendingApi(
                    onMarkNotificationRead = { throw IOException("offline") },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = notificationDao,
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            val single = repo.markNotificationReadResult("t1")
            assertTrue(single.exceptionOrNull() is OfflineActionQueuedException)
            assertFalse(
                notificationDao.state.value
                    .first { it.id == "t1" }
                    .isUnread,
            )
            assertEquals(1, dao.items.value.size)
            assertEquals(1, trigger.triggerCount)

            val batch = repo.markNotificationsReadResult(listOf("t2"))
            assertEquals(listOf("t2"), batch.queuedIds)
            assertEquals(0, batch.failedCount)
            assertFalse(
                notificationDao.state.value
                    .first { it.id == "t2" }
                    .isUnread,
            )
            assertEquals(2, dao.items.value.size)
            assertEquals(2, trigger.triggerCount)
        }

    @Test
    fun `postIssueComment enqueues on offline and timeout with isTimeout flag`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val trigger = RecordingSyncTrigger()
            var nextError: Throwable = UnknownHostException("offline")
            val api =
                suspendingApi(
                    onCreateIssueComment = { _, _, _, _ -> throw nextError },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            val offlineResult = repo.postIssueComment("acme", "app", 5, "offline comment")
            val offlineError = offlineResult.exceptionOrNull() as? OfflineActionQueuedException
            assertTrue(offlineError != null)
            assertFalse(offlineError!!.isTimeout)

            nextError = SocketTimeoutException("read timed out")
            val timeoutResult = repo.postIssueComment("acme", "app", 5, "timeout comment")
            val timeoutError = timeoutResult.exceptionOrNull() as? OfflineActionQueuedException
            assertTrue(timeoutError != null)
            assertTrue(timeoutError!!.isTimeout)

            assertEquals(2, dao.items.value.size)
            assertEquals(2, trigger.triggerCount)
        }

    @Test
    fun `postPullRequestComment enqueues ACTION_ISSUE_COMMENT on offline and timeout and replays cleanly`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val trigger = RecordingSyncTrigger()
            var nextError: Throwable? = UnknownHostException("offline")
            val postedComments = mutableListOf<Triple<String, Int, String>>()
            val api =
                suspendingApi(
                    onCreateIssueComment = { owner, repoName, number, body ->
                        nextError?.let { throw it }
                        postedComments += Triple("$owner/$repoName", number, body)
                        GitHubIssueCommentDto(
                            id = postedComments.size.toLong(),
                            body = body,
                            user = GitHubOwnerDto(login = "octocat", avatarUrl = ""),
                            createdAt = "2026-01-01T00:00:00Z",
                        )
                    },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            val offlineResult = repo.postPullRequestComment("acme/app", 17, "Offline PR reply")
            val offlineError = offlineResult.exceptionOrNull() as? OfflineActionQueuedException
            assertTrue(offlineError != null)
            assertEquals(OfflinePendingAction.ACTION_ISSUE_COMMENT, offlineError!!.actionType)
            assertFalse(offlineError.isTimeout)

            nextError = SocketTimeoutException("read timed out")
            val timeoutResult = repo.postPullRequestComment("acme/app", 17, "Timed out PR reply")
            val timeoutError = timeoutResult.exceptionOrNull() as? OfflineActionQueuedException
            assertTrue(timeoutError != null)
            assertEquals(OfflinePendingAction.ACTION_ISSUE_COMMENT, timeoutError!!.actionType)
            assertTrue(timeoutError.isTimeout)

            assertEquals(2, dao.items.value.size)
            assertEquals(2, trigger.triggerCount)

            nextError = null
            val replayed = repo.replayPendingActions().getOrThrow()
            assertEquals(2, replayed)
            assertEquals(
                listOf(
                    Triple("acme/app", 17, "Offline PR reply"),
                    Triple("acme/app", 17, "Timed out PR reply"),
                ),
                postedComments,
            )
            assertTrue(dao.items.value.isEmpty())
        }

    @Test
    fun `postPullRequestComment does not enqueue on permanent HTTP error`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val trigger = RecordingSyncTrigger()
            val api =
                suspendingApi(
                    onCreateIssueComment = { _, _, _, _ -> throw httpException(422) },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            val result = repo.postPullRequestComment("acme/app", 17, "invalid")
            assertTrue(result.isFailure)
            assertFalse(result.exceptionOrNull() is OfflineActionQueuedException)
            assertTrue(dao.items.value.isEmpty())
            assertEquals(0, trigger.triggerCount)
        }

    @Test
    fun `toggleStar reports queued status on transient failure while keeping optimistic state`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val repoDao = StubRepoDao().apply { upsertAll(listOf(sampleOfflineStarRepoEntity(isStarred = false))) }
            val repo =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = suspendingApi(onStarRepo = { _, _ -> throw UnknownHostException("offline") }),
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = RecordingSyncTrigger(),
                )
            val receivedEvents = mutableListOf<com.lithub.android.core.model.OfflineActionQueuedEvent>()
            val collector =
                launch(Dispatchers.Unconfined) {
                    repo.observeOfflineActionQueuedEvents().collect { receivedEvents += it }
                }
            try {
                val thrown = runCatching { repo.toggleStar("acme", "app") }.exceptionOrNull()
                val queued = thrown as? OfflineActionQueuedException
                assertTrue(queued != null)
                assertEquals(OfflinePendingAction.ACTION_STAR_REPO, queued!!.actionType)
                assertFalse(queued.isTimeout)
                assertTrue(repoDao.getByFullName("acme", "app")!!.isStarred)
                assertEquals(1, receivedEvents.size)
                assertEquals("acme/app", receivedEvents[0].targetKey)
                assertFalse(receivedEvents[0].isTimeout)
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun `setRepoStarred emits queued event on transient failure while keeping optimistic state`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val repoDao = StubRepoDao().apply { upsertAll(listOf(sampleOfflineStarRepoEntity(isStarred = true))) }
            val repo =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = suspendingApi(onUnstarRepo = { _, _ -> throw SocketTimeoutException("timed out") }),
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = RecordingSyncTrigger(),
                )
            val receivedEvents = mutableListOf<com.lithub.android.core.model.OfflineActionQueuedEvent>()
            val collector =
                launch(Dispatchers.Unconfined) {
                    repo.observeOfflineActionQueuedEvents().collect { receivedEvents += it }
                }
            try {
                val unstarResult = repo.setRepoStarred("acme", "app", starred = false)
                assertTrue(unstarResult.isSuccess)
                assertFalse(repoDao.getByFullName("acme", "app")!!.isStarred)
                assertEquals(1, receivedEvents.size)
                assertEquals(OfflinePendingAction.ACTION_STAR_REPO, receivedEvents[0].actionType)
                assertEquals("acme/app", receivedEvents[0].targetKey)
                assertTrue(receivedEvents[0].isTimeout)
            } finally {
                collector.cancel()
            }
        }

    private fun sampleOfflineStarRepoEntity(isStarred: Boolean): RepoEntity =
        RepoEntity(
            id = "acme/app",
            owner = "acme",
            name = "app",
            description = "",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFFA97BFFL,
            starsCount = 10,
            forksCount = 1,
            openIssuesCount = 0,
            openPrsCount = 0,
            defaultBranch = "main",
            isStarred = isStarred,
            isPinned = false,
            isPrivate = false,
            updatedAtRelative = "now",
            readmePreview = "",
        )

    @Test
    fun `replayPendingActions does not enqueue duplicate rows when replay fails`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val trigger = RecordingSyncTrigger()
            val api =
                suspendingApi(
                    onStarRepo = { _, _ -> throw UnknownHostException("still offline") },
                    onMarkNotificationRead = { _ -> throw IOException("still offline") },
                    onCreateIssueComment = { _, _, _, _ -> throw SocketTimeoutException("still offline") },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_STAR_REPO,
                    targetKey = "acme/one",
                    payloadJson = """{"starred":true}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 1L,
                ),
            )
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_MARK_NOTIFICATION_READ,
                    targetKey = "thread-1",
                    payloadJson = "{}",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 2L,
                ),
            )
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                    targetKey = "acme/one#3",
                    payloadJson = """{"body":"hi"}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 3L,
                ),
            )

            val replayed = repo.replayPendingActions().getOrThrow()
            assertEquals(0, replayed)
            assertEquals("Replay failure must not enqueue duplicate rows", 3, dao.items.value.size)
            assertTrue(dao.items.value.all { it.retryCount == 1 })
            assertEquals(0, trigger.triggerCount)
        }

    @Test
    fun `retry and discard recovery methods update failed rows and trigger sync`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val trigger = RecordingSyncTrigger()
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = suspendingApi(),
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            val failed1 =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_STAR_REPO,
                        targetKey = "acme/a",
                        payloadJson = """{"starred":true}""",
                        status = OfflinePendingAction.STATUS_FAILED,
                        retryCount = 5,
                        createdAtMs = 1L,
                    ),
                )
            val failed2 =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                        targetKey = "acme/b#2",
                        payloadJson = """{"body":"retry me"}""",
                        status = OfflinePendingAction.STATUS_FAILED,
                        retryCount = 5,
                        createdAtMs = 2L,
                    ),
                )
            val otherAccountFailed =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "other-user",
                        actionType = OfflinePendingAction.ACTION_STAR_REPO,
                        targetKey = "acme/c",
                        payloadJson = """{"starred":true}""",
                        status = OfflinePendingAction.STATUS_FAILED,
                        retryCount = 5,
                        createdAtMs = 3L,
                    ),
                )

            // Single retry resets status to PENDING and replays online without redundant background sync
            val retriedSingle = repo.retryFailedAction(failed1).getOrThrow()
            assertEquals(1, retriedSingle)
            assertTrue(dao.items.value.none { it.id == failed1 })
            assertEquals(0, trigger.triggerCount)

            // Insert a pending row and discard it explicitly
            val pendingToDiscard =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_STAR_REPO,
                        targetKey = "acme/discard-me",
                        payloadJson = """{"starred":true}""",
                        status = OfflinePendingAction.STATUS_PENDING,
                        retryCount = 0,
                        createdAtMs = 4L,
                    ),
                )
            repo.discardPendingAction(pendingToDiscard).getOrThrow()
            assertTrue(dao.items.value.none { it.id == pendingToDiscard })

            // Retry all failed actions (scoped to active account only) -> replays failed2,
            // leaves otherAccountFailed untouched, and does not schedule redundant background sync
            val retriedCount = repo.retryAllFailedActions().getOrThrow()
            assertEquals(1, retriedCount)
            assertTrue(dao.items.value.none { it.id == failed2 })
            assertEquals(
                OfflinePendingAction.STATUS_FAILED,
                dao.items.value
                    .first { it.id == otherAccountFailed }
                    .status,
            )
            assertEquals(0, trigger.triggerCount)

            // Re-insert a failed row for active account and discard all failed actions for active account
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                    targetKey = "acme/b#3",
                    payloadJson = """{"body":"drop me"}""",
                    status = OfflinePendingAction.STATUS_FAILED,
                    retryCount = 5,
                    createdAtMs = 5L,
                ),
            )
            val discardedCount = repo.discardAllFailedActions().getOrThrow()
            assertEquals(1, discardedCount)
            assertEquals(listOf(otherAccountFailed), dao.items.value.map { it.id })
        }

    private fun issueCommentAction(
        targetKey: String,
        body: String,
        status: String = OfflinePendingAction.STATUS_PENDING,
        retryCount: Int = 0,
        createdAtMs: Long = 1L,
    ): OfflinePendingActionEntity =
        OfflinePendingActionEntity(
            accountLogin = "octocat",
            actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
            targetKey = targetKey,
            payloadJson = """{"body":"$body"}""",
            status = status,
            retryCount = retryCount,
            createdAtMs = createdAtMs,
        )

    private fun testIssueCommentDto(
        id: Long,
        body: String,
    ): GitHubIssueCommentDto =
        GitHubIssueCommentDto(
            id = id,
            body = body,
            user = GitHubOwnerDto(login = "octocat", avatarUrl = ""),
            createdAt = "2026-01-01T00:00:00Z",
        )

    @Test
    fun `overlapping replayPendingActions calls serialize and post createIssueComment once per row`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val commentCalls = AtomicInteger(0)
            val firstStarted = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            val api =
                suspendingApi(
                    onCreateIssueComment = { _, _, _, body ->
                        commentCalls.incrementAndGet()
                        firstStarted.complete(Unit)
                        releaseFirst.await()
                        testIssueCommentDto(id = 1L, body = body)
                    },
                )
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                )
            dao.insert(issueCommentAction(targetKey = "acme/app#42", body = "post once"))

            val firstReplay = async { repo.replayPendingActions().getOrThrow() }
            withTimeout(5_000L) { firstStarted.await() }

            val secondReplay = async { repo.replayPendingActions().getOrThrow() }
            delay(100L)
            assertEquals("Concurrent replay must wait for mutex before calling API", 1, commentCalls.get())

            releaseFirst.complete(Unit)

            assertEquals(1, withTimeout(5_000L) { firstReplay.await() })
            assertEquals(0, withTimeout(5_000L) { secondReplay.await() })
            assertEquals(1, commentCalls.get())
            assertTrue(dao.items.value.isEmpty())
        }

    @Test
    fun `retry methods with concurrent trigger replay post createIssueComment once per row`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val postedBodies = Collections.synchronizedList(mutableListOf<String>())
            val workerJobs = Collections.synchronizedList(mutableListOf<Deferred<Int>>())
            lateinit var repo: DefaultLitHubRepository

            val trigger =
                RecordingSyncTrigger(
                    onTrigger = { workerJobs.add(async { repo.replayPendingActions().getOrThrow() }) },
                )
            val api =
                suspendingApi(
                    onCreateIssueComment = { _, _, _, body ->
                        delay(50L)
                        postedBodies.add(body)
                        testIssueCommentDto(id = postedBodies.size.toLong(), body = body)
                    },
                )
            repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            val failedSingle =
                dao.insert(
                    issueCommentAction("acme/app#10", "single retry", OfflinePendingAction.STATUS_FAILED, 5, 1L),
                )
            val failedBatch1 =
                dao.insert(
                    issueCommentAction("acme/app#11", "batch retry 1", OfflinePendingAction.STATUS_FAILED, 5, 2L),
                )
            val failedBatch2 =
                dao.insert(
                    issueCommentAction("acme/app#12", "batch retry 2", OfflinePendingAction.STATUS_FAILED, 5, 3L),
                )

            assertEquals(1, repo.retryFailedAction(failedSingle).getOrThrow())
            assertEquals(0, trigger.triggerCount)
            assertTrue(workerJobs.isEmpty())

            assertEquals(2, repo.retryAllFailedActions().getOrThrow())
            assertEquals(0, trigger.triggerCount)
            assertTrue(workerJobs.isEmpty())

            assertEquals(setOf("single retry", "batch retry 1", "batch retry 2"), postedBodies.toSet())
            assertEquals(3, postedBodies.size)
            assertTrue(dao.items.value.none { it.id in setOf(failedSingle, failedBatch1, failedBatch2) })
        }

    @Test
    fun `retry methods trigger immediate sync only when pending actions remain for active account`() =
        runBlocking {
            val dao = RecordingOfflinePendingActionDao()
            val shouldFailApi = AtomicBoolean(true)
            val api =
                suspendingApi(
                    onCreateIssueComment = { _, _, _, body ->
                        if (shouldFailApi.get()) {
                            throw IOException("still offline")
                        }
                        testIssueCommentDto(id = 1L, body = body)
                    },
                )
            val trigger = RecordingSyncTrigger()
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            val otherAccountPending =
                dao.insert(
                    issueCommentAction("acme/app#77", "other account", createdAtMs = 1L).copy(
                        accountLogin = "other-user",
                    ),
                )
            val failedSingle =
                dao.insert(
                    issueCommentAction("acme/app#20", "retry single", OfflinePendingAction.STATUS_FAILED, 5, 2L),
                )

            // Transient failure leaves row PENDING for active account -> triggers immediate sync once
            assertEquals(0, repo.retryFailedAction(failedSingle).getOrThrow())
            assertEquals(1, trigger.triggerCount)
            assertEquals(
                OfflinePendingAction.STATUS_PENDING,
                dao.items.value
                    .first { it.id == failedSingle }
                    .status,
            )

            // Once online, draining active-account pending rows does not trigger sync for other accounts
            shouldFailApi.set(false)
            assertEquals(1, repo.retryFailedAction(failedSingle).getOrThrow())
            assertEquals(1, trigger.triggerCount)
            assertTrue(dao.items.value.none { it.id == failedSingle })
            assertTrue(dao.items.value.any { it.id == otherAccountPending })

            // Batch retry with transient failure leaves rows PENDING -> triggers immediate sync once
            shouldFailApi.set(true)
            val failedBatch =
                dao.insert(
                    issueCommentAction("acme/app#21", "retry batch", OfflinePendingAction.STATUS_FAILED, 5, 3L),
                )
            assertEquals(0, repo.retryAllFailedActions().getOrThrow())
            assertEquals(2, trigger.triggerCount)
            assertEquals(
                OfflinePendingAction.STATUS_PENDING,
                dao.items.value
                    .first { it.id == failedBatch }
                    .status,
            )
        }

    @Test
    fun `retryFailedAction triggers immediate sync fallback when replay fails`() =
        runBlocking {
            val dao = RecordingOfflinePendingActionDao()
            val failingDao =
                object : OfflinePendingActionDao by dao {
                    override suspend fun getByAccountLoginsAndStatus(
                        accountLogins: List<String>,
                        status: String,
                    ): List<OfflinePendingActionEntity> {
                        if (status == OfflinePendingAction.STATUS_PENDING) {
                            error("Simulated replay DB error")
                        }
                        return dao.getByAccountLoginsAndStatus(accountLogins, status)
                    }
                }
            val trigger = RecordingSyncTrigger()
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = suspendingApi(),
                    offlinePendingActionDao = failingDao,
                    offlineSyncTrigger = trigger,
                )
            val failedForError =
                dao.insert(
                    issueCommentAction("acme/app#22", "db failure", OfflinePendingAction.STATUS_FAILED, 5, 4L),
                )
            assertTrue(repo.retryFailedAction(failedForError).isFailure)
            assertEquals(1, trigger.triggerCount)
        }

    @Test
    fun `cancelled replay reconciles succeeded rows before unlocking mutex for waiting caller`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val postedBodies = Collections.synchronizedList(mutableListOf<String>())
            val secondCommentStarted = CompletableDeferred<Unit>()
            val holdSecondComment = CompletableDeferred<Unit>()
            val secondCommentAttempts = AtomicInteger(0)

            val api =
                suspendingApi(
                    onCreateIssueComment = { _, _, _, body ->
                        if (body == "comment-2" && secondCommentAttempts.incrementAndGet() == 1) {
                            secondCommentStarted.complete(Unit)
                            holdSecondComment.await()
                        }
                        postedBodies.add(body)
                        testIssueCommentDto(id = postedBodies.size.toLong(), body = body)
                    },
                )
            val trigger = RecordingSyncTrigger()
            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = StubNotificationDao(),
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = api,
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                )

            val firstId =
                dao.insert(
                    issueCommentAction("acme/app#99", "comment-1", OfflinePendingAction.STATUS_FAILED, 5, 1L),
                )
            dao.insert(issueCommentAction("acme/app#99", "comment-2", createdAtMs = 2L))

            val cancelledForegroundJob = launch { repo.retryFailedAction(firstId) }
            withTimeout(5_000L) { secondCommentStarted.await() }

            val waitingWorker = async { repo.replayPendingActions().getOrThrow() }
            delay(100L)

            cancelledForegroundJob.cancel()
            cancelledForegroundJob.join()

            assertEquals(1, withTimeout(5_000L) { waitingWorker.await() })
            assertEquals("Cancelled foreground retry must schedule immediate sync fallback", 1, trigger.triggerCount)
            assertEquals(listOf("comment-1", "comment-2"), postedBodies)
            assertTrue(dao.items.value.isEmpty())
        }

    @Test
    fun `markNotificationsReadResult batches offline pending action inserts into one insertAll call`() =
        runBlocking(Dispatchers.Default) {
            val dao = RecordingOfflinePendingActionDao()
            val notificationDao = StubNotificationDao()
            val trigger = RecordingSyncTrigger()
            val fixedNowMs = 1_700_000_123_000L
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_MARK_NOTIFICATION_READ,
                    targetKey = "existing-thread",
                    payloadJson = """{"notificationId":"existing-thread"}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 100L,
                ),
            )
            dao.singleRowInsertCalls = 0

            val repo =
                DefaultLitHubRepository(
                    repoDao = StubRepoDao(),
                    notificationDao = notificationDao,
                    preferences = FakePreferences(activeLogin = "octocat"),
                    apiService = suspendingApi(onMarkNotificationRead = { throw IOException("offline") }),
                    offlinePendingActionDao = dao,
                    offlineSyncTrigger = trigger,
                    clock = { fixedNowMs },
                )

            val result =
                repo.markNotificationsReadResult(
                    listOf("Thread-1", " thread-1 ", "THREAD-1", "existing-thread", "  ", "thread-2", "thread-3"),
                )

            assertEquals(0, result.failedCount)
            assertEquals(1, dao.batchInsertCalls)
            assertEquals(0, dao.singleRowInsertCalls)
            assertEquals(1, trigger.triggerCount)

            val inserted = dao.items.value.drop(1)
            assertEquals(listOf("Thread-1", "thread-2", "thread-3"), inserted.map { it.targetKey })
            assertEquals(
                listOf(
                    """{"notificationId":"Thread-1"}""",
                    """{"notificationId":"thread-2"}""",
                    """{"notificationId":"thread-3"}""",
                ),
                inserted.map { it.payloadJson },
            )
            assertTrue(inserted.all { it.createdAtMs == fixedNowMs })

            // Re-enqueuing only already-pending or blank IDs must skip insertAll and sync trigger.
            repo.markNotificationsReadResult(listOf("EXISTING-THREAD", "thread-1", "   "))
            assertEquals(1, dao.batchInsertCalls)
            assertEquals(0, dao.singleRowInsertCalls)
            assertEquals(1, trigger.triggerCount)
        }
}
