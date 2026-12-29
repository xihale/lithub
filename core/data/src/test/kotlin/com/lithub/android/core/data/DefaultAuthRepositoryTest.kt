package com.lithub.android.core.data

import com.lithub.android.core.database.AuthSessionStore
import com.lithub.android.core.database.FastSessionSnapshot
import com.lithub.android.core.database.MultiAccountState
import com.lithub.android.core.database.MultiAccountStoreLogic
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.TokenReadResult
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.TokenRefreshResult
import com.lithub.android.core.network.DeviceCodeDto
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubOAuthApi
import com.lithub.android.core.network.GitHubUserDto
import com.lithub.android.core.network.OAuthTokenDto
import com.lithub.android.core.network.UnauthorizedEventBus
import dagger.Lazy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.Optional
import java.util.concurrent.atomic.AtomicInteger

class DefaultAuthRepositoryTest {
    private class FakeAuthSessionStore(
        initialToken: String?,
        initialUser: GitHubUser?,
    ) : AuthSessionStore {
        var token: String? = initialToken
        val cachedUserState = MutableStateFlow(initialUser)
        val clientIdState = MutableStateFlow<String?>(null)
        var pendingPkce: PendingPkceSession? = null
        var clearCount: Int = 0

        override val oauthClientIdFlow: Flow<String?> = clientIdState
        override val cachedUserFlow: Flow<GitHubUser?> = cachedUserState
        private val accountsState = MutableStateFlow<List<StoredAccount>>(emptyList())
        private val activeLoginState = MutableStateFlow<String?>(null)
        private val activeKeyState = MutableStateFlow<String?>(null)
        override val accounts: kotlinx.coroutines.flow.StateFlow<List<StoredAccount>> = accountsState
        override val activeAccountLogin: kotlinx.coroutines.flow.StateFlow<String?> = activeLoginState
        override val activeAccountKey: kotlinx.coroutines.flow.StateFlow<String?> = activeKeyState

        override suspend fun getAccessToken(): String? = token

        override suspend fun setAccessToken(token: String?) {
            this.token = token
        }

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

        override suspend fun clearAuthSession() {
            clearCount++
            token = null
            cachedUserState.value = null
            pendingPkce = null
            accountsState.value = emptyList()
            activeLoginState.value = null
            activeKeyState.value = null
        }

        override suspend fun addOrUpdateAccount(account: StoredAccount) {
            val next =
                MultiAccountStoreLogic.addOrUpdate(
                    MultiAccountState(accountsState.value, activeLoginState.value, activeKeyState.value),
                    account,
                )
            accountsState.value = next.accounts
            activeLoginState.value = next.activeAccountLogin
            activeKeyState.value = next.activeAccountKey
            token = next.activeAccount?.accessToken
        }

        override suspend fun switchAccount(login: String): Boolean = switchAccount(login, null)

        override suspend fun switchAccount(
            login: String,
            host: String?,
        ): Boolean {
            val (next, target) =
                MultiAccountStoreLogic.switchAccount(
                    MultiAccountState(accountsState.value, activeLoginState.value, activeKeyState.value),
                    login,
                    host,
                )
            if (target == null) return false
            accountsState.value = next.accounts
            activeLoginState.value = next.activeAccountLogin
            activeKeyState.value = next.activeAccountKey
            token = target.accessToken
            return true
        }

        override suspend fun removeAccount(login: String): StoredAccount? = removeAccount(login, null)

        override suspend fun removeAccount(
            login: String,
            host: String?,
        ): StoredAccount? {
            val (next, nextActive) =
                MultiAccountStoreLogic.removeAccount(
                    MultiAccountState(accountsState.value, activeLoginState.value, activeKeyState.value),
                    login,
                    host,
                )
            accountsState.value = next.accounts
            activeLoginState.value = next.activeAccountLogin
            activeKeyState.value = next.activeAccountKey
            token = nextActive?.accessToken
            return nextActive
        }
    }

    private fun fakeApiService(onGetAuthenticatedUser: () -> GitHubUserDto): GitHubApiService =
        Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getAuthenticatedUser", "getAuthenticatedUserForValidation" -> onGetAuthenticatedUser()
                else -> throw UnsupportedOperationException("Unexpected API call: ${method.name}")
            }
        } as GitHubApiService

    private fun fakeLitHubRepository(
        refreshCount: AtomicInteger,
        clearCount: AtomicInteger,
    ): LitHubRepository =
        Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            when {
                method.name.startsWith("refreshAll") -> {
                    refreshCount.incrementAndGet()
                    Result.success(Unit)
                }
                method.name == "clearLocalData" -> {
                    clearCount.incrementAndGet()
                    Unit
                }
                else -> throw UnsupportedOperationException("Unexpected repo call: ${method.name}")
            }
        } as LitHubRepository

    private fun fakeOAuthApi(): Lazy<GitHubOAuthApi> =
        Lazy {
            throw UnsupportedOperationException("OAuth API not used in this test")
        }

    private fun http401(): HttpException =
        HttpException(
            Response.error<Any>(401, "{}".toResponseBody("application/json".toMediaType())),
        )

    @Test
    fun `restoreSession clears session and transitions to Error on 401 even when cachedUser exists`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_revoked", initialUser = cachedUser)
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService = fakeApiService { throw http401() },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()

                assertEquals(1, store.clearCount)
                assertNull(store.token)
                assertNull(store.cachedUserState.value)
                assertEquals(1, clearLocalCount.get())
                assertEquals(0, refreshCount.get())
                val state = repo.authState.value
                assertTrue("Expected AuthState.Error but got $state", state is AuthState.Error)
                assertEquals(DefaultAuthRepository.SESSION_EXPIRED_MESSAGE, (state as AuthState.Error).message)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `restoreSession keeps cached SignedIn offline fallback on IOException`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_valid", initialUser = cachedUser)
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService = fakeApiService { throw IOException("No network") },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()

                assertEquals(0, store.clearCount)
                assertEquals(0, clearLocalCount.get())
                assertEquals(0, refreshCount.get())
                assertEquals(AuthState.SignedIn(cachedUser), repo.authState.value)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `restoreSession triggers refreshAll only after getAuthenticatedUser succeeds`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_valid", initialUser = cachedUser)
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat Updated",
                                    avatarUrl = "https://example/b.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()

                assertEquals(1, refreshCount.get())
                assertEquals(0, clearLocalCount.get())
                assertEquals("Octocat Updated", (repo.authState.value as AuthState.SignedIn).user.name)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `runtime unauthorized event clears session immediately without re-verifying GET user when no refresh token`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_valid", initialUser = cachedUser)
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val getUserCalls = AtomicInteger(0)
            val eventBus = UnauthorizedEventBus()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                getUserCalls.incrementAndGet()
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = eventBus,
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()
                assertTrue(repo.authState.value is AuthState.SignedIn)
                assertEquals(1, getUserCalls.get())

                val collectorJob = testScope.launch { repo.observeUnauthorizedEvents() }
                eventBus.notifyUnauthorized()
                delay(50)
                collectorJob.cancel()

                assertEquals(1, getUserCalls.get())
                assertEquals(1, store.clearCount)
                assertEquals(1, clearLocalCount.get())
                assertEquals(AuthState.Error(DefaultAuthRepository.SESSION_EXPIRED_MESSAGE), repo.authState.value)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `runtime unauthorized event rotates refresh token without calling GET user`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "gho_expired", initialUser = cachedUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "gho_expired",
                    authMethod = "device",
                    refreshToken = "ghr_old",
                    accessTokenExpiresAtEpochMs = 1_000L,
                    oauthClientId = "Ov23liTest",
                ),
            )
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val getUserCalls = AtomicInteger(0)
            val oauthRefreshCalls = AtomicInteger(0)
            val eventBus = UnauthorizedEventBus()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val oauthApi =
                Lazy<GitHubOAuthApi> {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, args ->
                        when (method.name) {
                            "refreshAccessToken" -> {
                                oauthRefreshCalls.incrementAndGet()
                                assertEquals("Ov23liTest", args?.get(0))
                                assertEquals("ghr_old", args?.get(1))
                                OAuthTokenDto(
                                    accessToken = "gho_new",
                                    refreshToken = "ghr_new",
                                    expiresIn = 28_800L,
                                )
                            }
                            else -> error("Unexpected OAuth call: ${method.name}")
                        }
                    } as GitHubOAuthApi
                }

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService =
                            fakeApiService {
                                getUserCalls.incrementAndGet()
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = eventBus,
                        scope = testScope,
                        autoStart = false,
                        clock = { 10_000L },
                    )

                // Seed signed-in state without proactive refresh for this test
                store.addOrUpdateAccount(
                    store.accounts.value
                        .first()
                        .copy(accessTokenExpiresAtEpochMs = 1_000_000L),
                )
                repo.restoreSession()
                assertTrue(repo.authState.value is AuthState.SignedIn)
                assertEquals(1, getUserCalls.get())

                val collectorJob = testScope.launch { repo.observeUnauthorizedEvents() }
                eventBus.notifyUnauthorized()
                delay(50)
                collectorJob.cancel()

                assertEquals(1, getUserCalls.get())
                assertEquals(1, oauthRefreshCalls.get())
                assertEquals(0, store.clearCount)
                assertEquals(0, clearLocalCount.get())
                assertEquals("gho_new", store.token)
                assertEquals(
                    "ghr_new",
                    store.accounts.value
                        .first()
                        .refreshToken,
                )
                assertEquals(
                    10_000L + 28_800_000L,
                    store.accounts.value
                        .first()
                        .accessTokenExpiresAtEpochMs,
                )
                assertTrue(repo.authState.value is AuthState.SignedIn)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `runtime unauthorized event preserves session when refresh fails with IOException`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "gho_valid", initialUser = cachedUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "gho_valid",
                    authMethod = "device",
                    refreshToken = "ghr_valid",
                    accessTokenExpiresAtEpochMs = 1_000_000L,
                    oauthClientId = "Ov23liTest",
                ),
            )
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val eventBus = UnauthorizedEventBus()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val oauthApi =
                Lazy<GitHubOAuthApi> {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, _ ->
                        when (method.name) {
                            "refreshAccessToken" -> throw IOException("Temporary network error")
                            else -> error("Unexpected OAuth call: ${method.name}")
                        }
                    } as GitHubOAuthApi
                }

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = eventBus,
                        scope = testScope,
                        autoStart = false,
                        clock = { 10_000L },
                    )

                repo.restoreSession()
                assertTrue(repo.authState.value is AuthState.SignedIn)

                val collectorJob = testScope.launch { repo.observeUnauthorizedEvents() }
                eventBus.notifyUnauthorized()
                delay(50)
                collectorJob.cancel()

                assertEquals(0, store.clearCount)
                assertEquals("gho_valid", store.token)
                assertEquals(0, clearLocalCount.get())
                assertTrue(repo.authState.value is AuthState.SignedIn)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `restoreSession proactively refreshes expiring access token`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "gho_expiring", initialUser = cachedUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "gho_expiring",
                    authMethod = "device",
                    refreshToken = "ghr_old",
                    accessTokenExpiresAtEpochMs = 200_000L,
                    oauthClientId = "Ov23liTest",
                ),
            )
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val oauthRefreshCalls = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val oauthApi =
                Lazy<GitHubOAuthApi> {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, _ ->
                        when (method.name) {
                            "refreshAccessToken" -> {
                                oauthRefreshCalls.incrementAndGet()
                                OAuthTokenDto(
                                    accessToken = "gho_fresh",
                                    refreshToken = "ghr_fresh",
                                    expiresIn = 28_800L,
                                )
                            }
                            else -> error("Unexpected OAuth call: ${method.name}")
                        }
                    } as GitHubOAuthApi
                }

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { 10_000L },
                    )

                repo.restoreSession()

                assertEquals(1, oauthRefreshCalls.get())
                assertEquals("gho_fresh", store.token)
                assertEquals(
                    "ghr_fresh",
                    store.accounts.value
                        .first()
                        .refreshToken,
                )
                assertTrue(repo.authState.value is AuthState.SignedIn)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `restoreSession keeps token and transitions to retryable Error on IOException when cachedUser is null`() =
        runBlocking {
            val store = FakeAuthSessionStore(initialToken = "ghp_valid", initialUser = null)
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService = fakeApiService { throw IOException("Offline") },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()

                assertEquals(0, store.clearCount)
                assertEquals("ghp_valid", store.token)
                assertEquals(0, clearLocalCount.get())
                assertTrue(
                    "Expected AuthState.Error but got ${repo.authState.value}",
                    repo.authState.value is AuthState.Error,
                )
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `PKCE session survives process death via AuthSessionStore and clears immediately on callback`() =
        runBlocking {
            val store = FakeAuthSessionStore(initialToken = null, initialUser = null)
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            var now = 1_000_000L

            val oauthApi =
                Lazy {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, _ ->
                        when (method.name) {
                            "exchangePkceCode" -> OAuthTokenDto(accessToken = "gho_pkce_token")
                            else -> throw UnsupportedOperationException("Unexpected OAuth call: ${method.name}")
                        }
                    } as GitHubOAuthApi
                }
            val apiService =
                fakeApiService {
                    GitHubUserDto(id = 7, login = "pkce-user", name = "PKCE User", avatarUrl = "https://example/p.png")
                }

            try {
                val firstInstance =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService = apiService,
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { now },
                    )

                val authUrl = firstInstance.buildPkceAuthUri(clientIdOverride = "Ov23liTestClient")
                assertTrue(!authUrl.isNullOrBlank())
                val savedSession = store.pendingPkce
                assertTrue(savedSession != null)

                // Simulate process death by constructing a fresh DefaultAuthRepository sharing only the store
                now += 60_000L
                val secondInstance =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService = apiService,
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { now },
                    )

                secondInstance.completePkceCallback(code = "auth-code-123", state = savedSession!!.state)

                assertNull(store.pendingPkce)
                assertEquals("gho_pkce_token", store.token)
                assertTrue(secondInstance.authState.value is AuthState.SignedIn)
                assertEquals("pkce-user", (secondInstance.authState.value as AuthState.SignedIn).user.login)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `PKCE session expires after 10 minutes and signOut clears persisted PKCE session`() =
        runBlocking {
            val store = FakeAuthSessionStore(initialToken = null, initialUser = null)
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            var now = 2_000_000L

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService = fakeApiService { throw AssertionError("Should not call API") },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { now },
                    )

                repo.buildPkceAuthUri(clientIdOverride = "Ov23liTestClient")
                val expiredState = store.pendingPkce!!.state
                now += DefaultAuthRepository.PKCE_SESSION_TTL_MS + 1L

                repo.completePkceCallback(code = "late-code", state = expiredState)
                assertNull(store.pendingPkce)
                assertTrue(repo.authState.value is AuthState.Error)

                repo.buildPkceAuthUri(clientIdOverride = "Ov23liTestClient")
                assertTrue(store.pendingPkce != null)
                repo.signOut()
                assertNull(store.pendingPkce)
                assertEquals(AuthState.SignedOut, repo.authState.value)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `completePkceCallback with no pending session does not disrupt active SignedIn session`() =
        runBlocking {
            val signedInUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_active_token", initialUser = signedInUser)
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()
                assertEquals(AuthState.SignedIn(signedInUser), repo.authState.value)

                repo.completePkceCallback(code = "forged-code", state = "forged-state")

                assertEquals(AuthState.SignedIn(signedInUser), repo.authState.value)
                assertEquals("ghp_active_token", store.token)
                assertEquals(0, store.clearCount)
                assertEquals(0, clearLocalCount.get())
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `completePkceCallback with mismatched state preserves active session and pending PKCE session`() =
        runBlocking {
            val signedInUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_active_token", initialUser = signedInUser)
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            var now = 3_000_000L

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { now },
                    )

                repo.restoreSession()
                assertEquals(AuthState.SignedIn(signedInUser), repo.authState.value)

                repo.buildPkceAuthUri(clientIdOverride = "Ov23liTestClient")
                val validSession = store.pendingPkce!!

                repo.completePkceCallback(code = "forged-code", state = "wrong-state")

                assertEquals(AuthState.SignedIn(signedInUser), repo.authState.value)
                assertEquals("ghp_active_token", store.token)
                assertEquals(validSession, store.pendingPkce)
                assertEquals(0, store.clearCount)
                assertEquals(0, clearLocalCount.get())
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `buildPkceAuthUri catches keystore errors and transitions to AuthState Error`() =
        runBlocking {
            val throwingStore =
                object : AuthSessionStore {
                    override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
                    override val cachedUserFlow: Flow<GitHubUser?> = MutableStateFlow(null)

                    override suspend fun getAccessToken(): String? = null

                    override suspend fun setAccessToken(token: String?) = Unit

                    override suspend fun setOAuthClientId(clientId: String?) = Unit

                    override suspend fun setCachedUser(user: GitHubUser?) = Unit

                    override suspend fun getPendingPkceSession(): PendingPkceSession? = null

                    override suspend fun setPendingPkceSession(session: PendingPkceSession?): Unit =
                        throw IllegalStateException("Keystore unavailable")

                    override suspend fun clearAuthSession() = Unit
                }
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService = fakeApiService { throw AssertionError("Should not call API") },
                        preferences = throwingStore,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                val uri = repo.buildPkceAuthUri(clientIdOverride = "Ov23liTestClient")
                assertNull(uri)
                assertTrue(repo.authState.value is AuthState.Error)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `restoreSession skips getAccessToken when fast snapshot has no credentials`() =
        runBlocking {
            var tokenReads = 0
            val fastSignedOutStore =
                object : AuthSessionStore {
                    override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
                    override val cachedUserFlow: Flow<GitHubUser?> = MutableStateFlow(null)

                    override suspend fun getFastSessionSnapshot(): FastSessionSnapshot =
                        FastSessionSnapshot(hasStoredCredentials = false, cachedUser = null)

                    override suspend fun getAccessToken(): String? {
                        tokenReads++
                        return null
                    }

                    override suspend fun setAccessToken(token: String?) = Unit

                    override suspend fun setOAuthClientId(clientId: String?) = Unit

                    override suspend fun setCachedUser(user: GitHubUser?) = Unit

                    override suspend fun getPendingPkceSession(): PendingPkceSession? = null

                    override suspend fun setPendingPkceSession(session: PendingPkceSession?) = Unit

                    override suspend fun clearAuthSession() = Unit
                }
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService = fakeApiService { throw AssertionError("Should not call API") },
                        preferences = fastSignedOutStore,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()
                assertEquals(AuthState.SignedOut, repo.authState.value)
                assertEquals(0, tokenReads)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `restoreSession unblocks SignedIn from fast snapshot before getAccessToken runs`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            var stateObservedDuringTokenRead: AuthState? = null
            lateinit var repoRef: DefaultAuthRepository
            val fastSignedInStore =
                object : AuthSessionStore {
                    override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
                    override val cachedUserFlow: Flow<GitHubUser?> = MutableStateFlow(cachedUser)

                    override suspend fun getFastSessionSnapshot(): FastSessionSnapshot =
                        FastSessionSnapshot(hasStoredCredentials = true, cachedUser = cachedUser)

                    override suspend fun getAccessToken(): String? {
                        stateObservedDuringTokenRead = repoRef.authState.value
                        return "ghp_valid"
                    }

                    override suspend fun setAccessToken(token: String?) = Unit

                    override suspend fun setOAuthClientId(clientId: String?) = Unit

                    override suspend fun setCachedUser(user: GitHubUser?) = Unit

                    override suspend fun getPendingPkceSession(): PendingPkceSession? = null

                    override suspend fun setPendingPkceSession(session: PendingPkceSession?) = Unit

                    override suspend fun clearAuthSession() = Unit
                }
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

            try {
                repoRef =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = fastSignedInStore,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repoRef.restoreSession()
                assertEquals(AuthState.SignedIn(cachedUser), stateObservedDuringTokenRead)
                assertEquals(AuthState.SignedIn(cachedUser), repoRef.authState.value)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `failed signInWithEnterprisePat preserves existing stored accounts and active SignedIn state`() =
        runBlocking {
            val existingUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_existing", initialUser = existingUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "ghp_existing",
                    authMethod = "token",
                ),
            )
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            var failValidation = false

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                if (failValidation) throw http401()
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)

                failValidation = true
                val result = repo.signInWithEnterprisePat("github.company.com", "ghp_bad_token")
                assertTrue(result.isFailure)
                assertEquals(0, store.clearCount)
                assertEquals("ghp_existing", store.token)
                assertEquals(1, store.accounts.value.size)
                assertEquals("octocat", store.activeAccountLogin.value)
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `restoreSession preserves cached SignedIn state on transient Keystore error`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val transientStore =
                object : AuthSessionStore {
                    override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
                    override val cachedUserFlow: Flow<GitHubUser?> = MutableStateFlow(cachedUser)

                    override suspend fun getFastSessionSnapshot(): FastSessionSnapshot =
                        FastSessionSnapshot(hasStoredCredentials = true, cachedUser = cachedUser)

                    override suspend fun getAccessToken(): String? = null

                    override suspend fun readAccessToken(): TokenReadResult =
                        TokenReadResult.TransientError(IllegalStateException("Keystore temporarily locked"))

                    override suspend fun setAccessToken(token: String?) = Unit

                    override suspend fun setOAuthClientId(clientId: String?) = Unit

                    override suspend fun setCachedUser(user: GitHubUser?) = Unit

                    override suspend fun getPendingPkceSession(): PendingPkceSession? = null

                    override suspend fun setPendingPkceSession(session: PendingPkceSession?) = Unit

                    override suspend fun clearAuthSession() = Unit
                }
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                throw AssertionError(
                                    "Should not call API on transient Keystore error",
                                )
                            },
                        preferences = transientStore,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()
                assertEquals(AuthState.SignedIn(cachedUser), repo.authState.value)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `switchAccount and removeAccount update authState and clear local data atomically`() =
        runBlocking {
            val store = FakeAuthSessionStore(initialToken = "ghp_pub", initialUser = null)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Public Octo",
                    avatarUrl = "https://github.com/octocat.png",
                    accessToken = "ghp_pub",
                    authMethod = "token",
                    host = StoredAccount.DEFAULT_HOST,
                ),
            )
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Corp Octo",
                    avatarUrl = "https://git.corp.example/octocat.png",
                    accessToken = "ghp_corp",
                    authMethod = "enterprise_pat",
                    host = "git.corp.example",
                    apiBaseUrl = "https://git.corp.example/api/v3/",
                    webBaseUrl = "https://git.corp.example/",
                ),
            )
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Verified Octo",
                                    avatarUrl = "https://example/v.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                assertTrue(repo.switchAccount("octocat", host = StoredAccount.DEFAULT_HOST))
                assertEquals("github.com/octocat", store.activeAccountKey.value)
                assertTrue(repo.authState.value is AuthState.SignedIn)
                assertEquals(1, clearLocalCount.get())

                assertTrue(repo.removeAccount("octocat", host = StoredAccount.DEFAULT_HOST))
                assertEquals(1, store.accounts.value.size)
                assertEquals("git.corp.example/octocat", store.activeAccountKey.value)
                assertTrue(repo.authState.value is AuthState.SignedIn)
                assertEquals(2, clearLocalCount.get())

                assertTrue(repo.removeAccount("octocat", host = "git.corp.example"))
                assertTrue(store.accounts.value.isEmpty())
                assertEquals(AuthState.SignedOut, repo.authState.value)
                assertEquals(3, clearLocalCount.get())
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `refreshOnUnauthorized skips redundant rotation when token already changed`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghu_new", initialUser = cachedUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "ghu_new",
                    authMethod = "device",
                    refreshToken = "ghr_new",
                    accessTokenExpiresAtEpochMs = 1_000_000L,
                    oauthClientId = "Ov23liTest",
                ),
            )
            val oauthCalls = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val oauthApi =
                Lazy<GitHubOAuthApi> {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, _ ->
                        if (method.name == "refreshAccessToken") {
                            oauthCalls.incrementAndGet()
                        }
                        error("Should not rotate when token already changed")
                    } as GitHubOAuthApi
                }
            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { 10_000L },
                    )

                repo.restoreSession()
                val result = repo.refreshOnUnauthorized(failedToken = "ghu_old")

                assertEquals(TokenRefreshResult.Refreshed, result)
                assertEquals(0, oauthCalls.get())
                assertEquals("ghu_new", store.token)
                assertEquals(0, store.clearCount)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `refreshOnUnauthorized preserves session on HTTP 429 and temporarily_unavailable OAuth errors`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghu_old", initialUser = cachedUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "ghu_old",
                    authMethod = "device",
                    refreshToken = "ghr_valid",
                    accessTokenExpiresAtEpochMs = 1_000_000L,
                    oauthClientId = "Ov23liTest",
                ),
            )
            var mode = 0
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val oauthApi =
                Lazy<GitHubOAuthApi> {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, _ ->
                        if (method.name == "refreshAccessToken") {
                            if (mode == 0) {
                                throw HttpException(
                                    Response.error<Any>(429, "{}".toResponseBody("application/json".toMediaType())),
                                )
                            } else {
                                OAuthTokenDto(error = "temporarily_unavailable", errorDescription = "Try again")
                            }
                        } else {
                            error("Unexpected OAuth call: ${method.name}")
                        }
                    } as GitHubOAuthApi
                }
            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { 10_000L },
                    )

                repo.restoreSession()
                assertEquals(TokenRefreshResult.TransientFailure, repo.refreshOnUnauthorized("ghu_old"))
                assertEquals(0, store.clearCount)
                assertEquals("ghu_old", store.token)

                mode = 1
                assertEquals(TokenRefreshResult.TransientFailure, repo.refreshOnUnauthorized("ghu_old"))
                assertEquals(0, store.clearCount)
                assertEquals("ghu_old", store.token)
                assertTrue(repo.authState.value is AuthState.SignedIn)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `failed secondary signInWithPersonalAccessToken preserves SignedIn state, returns failure, and emits error`() =
        runBlocking {
            val existingUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_existing", initialUser = existingUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "ghp_existing",
                    authMethod = "token",
                ),
            )
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            var failValidation = false

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                if (failValidation) throw http401()
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)

                val receivedErrors = mutableListOf<String>()
                val collectorJob =
                    testScope.launch {
                        repo.secondaryAuthErrors.collect { receivedErrors += it }
                    }

                val blankResult = repo.signInWithPersonalAccessToken("   ")
                assertTrue(blankResult.isFailure)
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)

                failValidation = true
                val invalidResult = repo.signInWithPersonalAccessToken("ghp_invalid")
                assertTrue(invalidResult.isFailure)
                assertEquals(0, store.clearCount)
                assertEquals(0, clearLocalCount.get())
                assertEquals("ghp_existing", store.token)
                assertEquals(1, store.accounts.value.size)
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)
                assertEquals(2, receivedErrors.size)
                assertEquals("Personal access token cannot be empty.", receivedErrors[0])
                assertTrue(receivedErrors[1].isNotBlank())
                collectorJob.cancel()
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `failed secondary Device Flow and cancelDeviceFlow preserve SignedIn state`() =
        runBlocking {
            val existingUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_existing", initialUser = existingUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "ghp_existing",
                    authMethod = "token",
                ),
            )
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            var failDeviceCode = false
            val oauthApi =
                Lazy<GitHubOAuthApi> {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, _ ->
                        when (method.name) {
                            "requestDeviceCode" -> {
                                if (failDeviceCode) {
                                    throw IOException("Network unavailable")
                                }
                                DeviceCodeDto(
                                    deviceCode = "dev-code-123",
                                    userCode = "ABCD-1234",
                                    verificationUri = "https://github.com/login/device",
                                    expiresIn = 900,
                                    interval = 60,
                                )
                            }
                            "pollDeviceToken" -> OAuthTokenDto(error = "authorization_pending")
                            else -> error("Unexpected OAuth call: ${method.name}")
                        }
                    } as GitHubOAuthApi
                }

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)

                val receivedErrors = mutableListOf<String>()
                val collectorJob =
                    testScope.launch {
                        repo.secondaryAuthErrors.collect { receivedErrors += it }
                    }

                // Missing client ID fails and preserves SignedIn
                val missingClientResult = repo.startDeviceFlow(clientIdOverride = "")
                assertTrue(missingClientResult.isFailure)
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)
                assertEquals(1, receivedErrors.size)

                // Network error requesting device code fails and restores SignedIn
                failDeviceCode = true
                val networkFailResult = repo.startDeviceFlow(clientIdOverride = "Ov23liTestClient")
                assertTrue(networkFailResult.isFailure)
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)
                assertEquals(2, receivedErrors.size)

                // Starting Device Flow and cancelling restores SignedIn without emitting an error
                failDeviceCode = false
                val startedResult = repo.startDeviceFlow(clientIdOverride = "Ov23liTestClient")
                assertTrue(startedResult.isSuccess)
                assertTrue(repo.authState.value is AuthState.AwaitingDeviceApproval)

                repo.cancelDeviceFlow()
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)
                assertEquals(2, receivedErrors.size)
                assertEquals(0, store.clearCount)
                assertEquals(0, clearLocalCount.get())
                assertEquals("ghp_existing", store.token)
                collectorJob.cancel()
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `failed secondary PKCE buildPkceAuthUri and completePkceCallback preserve SignedIn state and return failure`() =
        runBlocking {
            val existingUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_existing", initialUser = existingUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "ghp_existing",
                    authMethod = "token",
                ),
            )
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            var now = 5_000_000L
            var exchangeError: Throwable? = null
            val oauthApi =
                Lazy<GitHubOAuthApi> {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, _ ->
                        when (method.name) {
                            "exchangePkceCode" -> {
                                exchangeError?.let { throw it }
                                OAuthTokenDto(
                                    error = "bad_verification_code",
                                    errorDescription =
                                        "The code passed is incorrect or expired.",
                                )
                            }
                            else -> error("Unexpected OAuth call: ${method.name}")
                        }
                    } as GitHubOAuthApi
                }

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { now },
                    )

                repo.restoreSession()
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)

                val receivedErrors = mutableListOf<String>()
                val collectorJob =
                    testScope.launch {
                        repo.secondaryAuthErrors.collect { receivedErrors += it }
                    }

                // Missing client ID in buildPkceAuthUri preserves SignedIn and emits error
                assertNull(repo.buildPkceAuthUri(clientIdOverride = ""))
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)
                assertEquals(1, receivedErrors.size)

                // Valid buildPkceAuthUri followed by failed exchangePkceCode restores SignedIn and returns failure
                val authUri = repo.buildPkceAuthUri(clientIdOverride = "Ov23liTestClient")
                assertTrue(!authUri.isNullOrBlank())
                val state1 = store.pendingPkce!!.state
                val badCodeResult = repo.completePkceCallback(code = "bad-code", state = state1)
                assertTrue(badCodeResult.isFailure)
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)
                assertEquals(2, receivedErrors.size)
                assertEquals("The code passed is incorrect or expired.", receivedErrors[1])

                // Network error during exchangePkceCode also restores SignedIn and returns failure
                repo.buildPkceAuthUri(clientIdOverride = "Ov23liTestClient")
                val state2 = store.pendingPkce!!.state
                exchangeError = IOException("Connection reset")
                val networkResult = repo.completePkceCallback(code = "code-2", state = state2)
                assertTrue(networkResult.isFailure)
                assertEquals(AuthState.SignedIn(existingUser), repo.authState.value)
                assertEquals(3, receivedErrors.size)
                assertEquals(0, store.clearCount)
                assertEquals(0, clearLocalCount.get())
                assertEquals("ghp_existing", store.token)
                collectorJob.cancel()
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `re-authenticating same account emits signInCompletions and updates token`() =
        runBlocking {
            val existingUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_old", initialUser = existingUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "ghp_old",
                    authMethod = "token",
                ),
            )
            val refreshCount = AtomicInteger(0)
            val clearLocalCount = AtomicInteger(0)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(refreshCount, clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()
                val completions = mutableListOf<AuthSession>()
                val collectorJob =
                    testScope.launch {
                        repo.signInCompletions.collect { completions += it }
                    }

                val result = repo.signInWithPersonalAccessToken("ghp_refreshed")
                assertTrue(result.isSuccess)
                assertEquals("ghp_refreshed", store.token)
                assertEquals(0, clearLocalCount.get())
                assertEquals(1, completions.size)
                assertEquals("octocat", completions.first().user.login)
                collectorJob.cancel()
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `signOut and switchAccount complete immediately while OAuth refresh is in flight`() =
        runBlocking {
            val store = FakeAuthSessionStore(initialToken = "gho_expired_a", initialUser = null)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octo-b",
                    displayName = "Octo B",
                    avatarUrl = "https://example/b.png",
                    accessToken = "ghp_account_b",
                    authMethod = "enterprise_pat",
                    host = "git.corp.example",
                    apiBaseUrl = "https://git.corp.example/api/v3/",
                    webBaseUrl = "https://git.corp.example/",
                ),
            )
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octo-a",
                    displayName = "Octo A",
                    avatarUrl = "https://example/a.png",
                    accessToken = "gho_expired_a",
                    authMethod = "device",
                    refreshToken = "ghr_a",
                    accessTokenExpiresAtEpochMs = 1_000_000L,
                    oauthClientId = "Ov23liTest",
                ),
            )

            val refreshEntered = CompletableDeferred<Unit>()
            val releaseRefresh = CompletableDeferred<OAuthTokenDto>()
            val oauthApi =
                Lazy<GitHubOAuthApi> {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, _ ->
                        if (method.name == "refreshAccessToken") {
                            refreshEntered.complete(Unit)
                            runBlocking { releaseRefresh.await() }
                        } else {
                            error("Unexpected OAuth call: ${method.name}")
                        }
                    } as GitHubOAuthApi
                }

            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octo-a",
                                    name = "Octo A",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { 10_000L },
                    )

                repo.restoreSession()
                assertTrue(repo.authState.value is AuthState.SignedIn)

                val refreshJob =
                    async(Dispatchers.IO) {
                        repo.refreshOnUnauthorized("gho_expired_a")
                    }
                withTimeout(1_000L) { refreshEntered.await() }

                // switchAccount must not block on the suspended refreshAccessToken call
                val switched =
                    withTimeout(500L) {
                        repo.switchAccount("octo-b", host = "git.corp.example")
                    }
                assertTrue(switched)
                assertEquals("git.corp.example/octo-b", store.activeAccountKey.value)
                assertEquals("ghp_account_b", store.token)

                // signOut must also complete immediately while the old refresh is still suspended
                withTimeout(500L) {
                    repo.signOut()
                }
                assertEquals(AuthState.SignedOut, repo.authState.value)
                assertNull(store.token)

                releaseRefresh.complete(
                    OAuthTokenDto(
                        accessToken = "gho_stale_after_signout",
                        refreshToken = "ghr_stale",
                        expiresIn = 3600L,
                    ),
                )
                refreshJob.await()

                assertEquals(AuthState.SignedOut, repo.authState.value)
                assertNull(store.token)
            } finally {
                if (!releaseRefresh.isCompleted) {
                    releaseRefresh.complete(OAuthTokenDto(error = "temporarily_unavailable"))
                }
                testScope.cancel()
            }
        }

    @Test
    fun `stale OAuth refresh completion after switchAccount does not overwrite or expire new session`() =
        runBlocking {
            val store = FakeAuthSessionStore(initialToken = "gho_expired_a", initialUser = null)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octo-b",
                    displayName = "Octo B",
                    avatarUrl = "https://example/b.png",
                    accessToken = "ghp_account_b",
                    authMethod = "enterprise_pat",
                    host = "git.corp.example",
                    apiBaseUrl = "https://git.corp.example/api/v3/",
                    webBaseUrl = "https://git.corp.example/",
                ),
            )
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octo-a",
                    displayName = "Octo A",
                    avatarUrl = "https://example/a.png",
                    accessToken = "gho_expired_a",
                    authMethod = "device",
                    refreshToken = "ghr_a",
                    accessTokenExpiresAtEpochMs = 1_000_000L,
                    oauthClientId = "Ov23liTest",
                ),
            )

            val clearLocalCount = AtomicInteger(0)
            val refreshEntered = CompletableDeferred<Unit>()
            val releaseRefresh = CompletableDeferred<OAuthTokenDto>()
            val oauthApi =
                Lazy<GitHubOAuthApi> {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, _ ->
                        if (method.name == "refreshAccessToken") {
                            refreshEntered.complete(Unit)
                            runBlocking { releaseRefresh.await() }
                        } else {
                            error("Unexpected OAuth call: ${method.name}")
                        }
                    } as GitHubOAuthApi
                }

            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octo-b",
                                    name = "Octo B",
                                    avatarUrl = "https://example/b.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), clearLocalCount),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { 10_000L },
                    )

                repo.restoreSession()
                val refreshJob =
                    async(Dispatchers.IO) {
                        repo.refreshOnUnauthorized("gho_expired_a")
                    }
                withTimeout(1_000L) { refreshEntered.await() }

                assertTrue(repo.switchAccount("octo-b", host = "git.corp.example"))
                assertEquals("git.corp.example/octo-b", store.activeAccountKey.value)
                assertEquals("ghp_account_b", store.token)
                val clearsAfterSwitch = clearLocalCount.get()

                // Release stale refresh with a permanent failure error; must NOT clear or expire Account B
                releaseRefresh.complete(OAuthTokenDto(error = "bad_refresh_token", errorDescription = "Revoked"))
                val outcome = refreshJob.await()

                assertEquals(TokenRefreshResult.TransientFailure, outcome)
                assertEquals("git.corp.example/octo-b", store.activeAccountKey.value)
                assertEquals("ghp_account_b", store.token)
                assertEquals(0, store.clearCount)
                assertEquals(clearsAfterSwitch, clearLocalCount.get())
                assertTrue(repo.authState.value is AuthState.SignedIn)
            } finally {
                if (!releaseRefresh.isCompleted) {
                    releaseRefresh.complete(OAuthTokenDto(error = "temporarily_unavailable"))
                }
                testScope.cancel()
            }
        }

    @Test
    fun `20 parallel refreshOnUnauthorized calls coalesce to one OAuth call without mutex stall`() =
        runBlocking {
            val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "gho_expired", initialUser = cachedUser)
            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/a.png",
                    accessToken = "gho_expired",
                    authMethod = "device",
                    refreshToken = "ghr_old",
                    accessTokenExpiresAtEpochMs = 1_000_000L,
                    oauthClientId = "Ov23liTest",
                ),
            )

            val oauthRefreshCalls = AtomicInteger(0)
            val refreshDelayMs = 200L
            val oauthApi =
                Lazy<GitHubOAuthApi> {
                    Proxy.newProxyInstance(
                        GitHubOAuthApi::class.java.classLoader,
                        arrayOf(GitHubOAuthApi::class.java),
                    ) { _, method, _ ->
                        if (method.name == "refreshAccessToken") {
                            oauthRefreshCalls.incrementAndGet()
                            Thread.sleep(refreshDelayMs)
                            OAuthTokenDto(
                                accessToken = "gho_rotated",
                                refreshToken = "ghr_rotated",
                                expiresIn = 28_800L,
                            )
                        } else {
                            error("Unexpected OAuth call: ${method.name}")
                        }
                    } as GitHubOAuthApi
                }

            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = oauthApi,
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                        clock = { 10_000L },
                    )

                repo.restoreSession()
                val startNs = System.nanoTime()
                val results =
                    (1..20)
                        .map {
                            async(Dispatchers.IO) {
                                repo.refreshOnUnauthorized("gho_expired")
                            }
                        }.awaitAll()
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

                assertEquals("Expected 1 OAuth refresh call for 20 parallel 401s", 1, oauthRefreshCalls.get())
                results.forEach { assertEquals(TokenRefreshResult.Refreshed, it) }
                assertEquals("gho_rotated", store.token)
                assertEquals(
                    "ghr_rotated",
                    store.accounts.value
                        .first()
                        .refreshToken,
                )
                assertTrue(
                    "Expected 20 coalesced refreshes to complete within a single round trip (< 1500 ms), took " +
                        "${elapsedMs}ms",
                    elapsedMs < 1_500L,
                )
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `completePkceCallback with no pending session transitions signed-out state to AuthState Error`() =
        runBlocking {
            val store = FakeAuthSessionStore(initialToken = null, initialUser = null)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService = fakeApiService { throw AssertionError("Should not call API") },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                val result = repo.completePkceCallback(code = "stale-code", state = "stale-state")

                assertTrue(result.isFailure)
                val state = repo.authState.value
                assertTrue("Expected AuthState.Error but got $state", state is AuthState.Error)
                assertEquals(GitHubError.AuthPkceSessionMissing, (state as AuthState.Error).error)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `completePkceCallback with no pending session emits secondaryAuthError without overwriting SignedIn`() =
        runBlocking {
            val signedInUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val store = FakeAuthSessionStore(initialToken = "ghp_active_token", initialUser = signedInUser)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val receivedMessages = mutableListOf<String>()
            try {
                val repo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                repo.restoreSession()
                val collector =
                    testScope.launch {
                        repo.secondaryAuthErrors.collect { receivedMessages += it }
                    }

                val result = repo.completePkceCallback(code = "stale-code", state = "stale-state")
                collector.cancel()

                assertTrue(result.isFailure)
                assertEquals(AuthState.SignedIn(signedInUser), repo.authState.value)
                assertEquals(1, receivedMessages.size)
                assertTrue(receivedMessages.first().contains("expired", ignoreCase = true))
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun `reportPkceCallbackError reports denied and incomplete callbacks without overwriting SignedIn`() =
        runBlocking {
            val store = FakeAuthSessionStore(initialToken = null, initialUser = null)
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val signedOutRepo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService = fakeApiService { throw AssertionError("Should not call API") },
                        preferences = store,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )

                signedOutRepo.reportPkceCallbackError(error = "access_denied")
                val deniedState = signedOutRepo.authState.value
                assertTrue(deniedState is AuthState.Error)
                assertEquals(GitHubError.AuthCanceled, (deniedState as AuthState.Error).error)

                signedOutRepo.reportPkceCallbackError(error = "invalid_callback")
                val incompleteState = signedOutRepo.authState.value
                assertTrue(incompleteState is AuthState.Error)
                assertEquals(GitHubError.AuthCallbackIncomplete, (incompleteState as AuthState.Error).error)

                val signedInUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
                val signedInStore = FakeAuthSessionStore(initialToken = "ghp_active", initialUser = signedInUser)
                val signedInRepo =
                    DefaultAuthRepository(
                        oauthApi = fakeOAuthApi(),
                        apiService =
                            fakeApiService {
                                GitHubUserDto(
                                    id = 1,
                                    login = "octocat",
                                    name = "Octocat",
                                    avatarUrl = "https://example/a.png",
                                )
                            },
                        preferences = signedInStore,
                        litHubRepository = fakeLitHubRepository(AtomicInteger(0), AtomicInteger(0)),
                        clientIdProvider = Optional.empty(),
                        unauthorizedEventBus = UnauthorizedEventBus(),
                        scope = testScope,
                        autoStart = false,
                    )
                signedInRepo.restoreSession()
                val messages = mutableListOf<String>()
                val collector =
                    testScope.launch {
                        signedInRepo.secondaryAuthErrors.collect { messages += it }
                    }

                signedInRepo.reportPkceCallbackError(error = "access_denied")
                collector.cancel()

                assertEquals(AuthState.SignedIn(signedInUser), signedInRepo.authState.value)
                assertEquals(1, messages.size)
                assertTrue(messages.first().contains("canceled", ignoreCase = true))
            } finally {
                testScope.cancel()
            }
        }
}
