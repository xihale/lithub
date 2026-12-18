package com.lithub.android.core.data

import com.lithub.android.core.database.AuthSessionStore
import com.lithub.android.core.database.FastSessionSnapshot
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubOAuthApi
import com.lithub.android.core.network.GitHubUserDto
import com.lithub.android.core.network.OAuthTokenDto
import com.lithub.android.core.network.UnauthorizedEventBus
import dagger.Lazy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
        }
    }

    private fun fakeApiService(onGetAuthenticatedUser: () -> GitHubUserDto): GitHubApiService =
        Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getAuthenticatedUser" -> onGetAuthenticatedUser()
                else -> throw UnsupportedOperationException("Unexpected API call: ${method.name}")
            }
        } as GitHubApiService

    private fun fakeLitHubRepository(
        refreshCount: AtomicInteger,
        clearCount: AtomicInteger,
    ): LitHubRepository = Proxy.newProxyInstance(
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

    private fun fakeOAuthApi(): Lazy<GitHubOAuthApi> = Lazy {
        throw UnsupportedOperationException("OAuth API not used in this test")
    }

    private fun http401(): HttpException = HttpException(
        Response.error<Any>(401, "{}".toResponseBody("application/json".toMediaType())),
    )

    @Test
    fun `restoreSession clears session and transitions to Error on 401 even when cachedUser exists`() = runBlocking {
        val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val store = FakeAuthSessionStore(initialToken = "ghp_revoked", initialUser = cachedUser)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val repo = DefaultAuthRepository(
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
    fun `restoreSession keeps cached SignedIn offline fallback on IOException`() = runBlocking {
        val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val store = FakeAuthSessionStore(initialToken = "ghp_valid", initialUser = cachedUser)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val repo = DefaultAuthRepository(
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
    fun `restoreSession triggers refreshAll only after getAuthenticatedUser succeeds`() = runBlocking {
        val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val store = FakeAuthSessionStore(initialToken = "ghp_valid", initialUser = cachedUser)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val repo = DefaultAuthRepository(
                oauthApi = fakeOAuthApi(),
                apiService = fakeApiService {
                    GitHubUserDto(id = 1, login = "octocat", name = "Octocat Updated", avatarUrl = "https://example/b.png")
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
    fun `runtime unauthorized event clears session when SignedIn and GET user confirms 401`() = runBlocking {
        val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val store = FakeAuthSessionStore(initialToken = "ghp_valid", initialUser = cachedUser)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val eventBus = UnauthorizedEventBus()
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var revoked = false

        try {
            val repo = DefaultAuthRepository(
                oauthApi = fakeOAuthApi(),
                apiService = fakeApiService {
                    if (revoked) throw http401()
                    GitHubUserDto(id = 1, login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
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

            revoked = true
            val collectorJob = testScope.launch { repo.observeUnauthorizedEvents() }
            eventBus.notifyUnauthorized()
            delay(50)
            collectorJob.cancel()

            assertEquals(1, store.clearCount)
            assertEquals(1, clearLocalCount.get())
            assertEquals(AuthState.Error(DefaultAuthRepository.SESSION_EXPIRED_MESSAGE), repo.authState.value)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun `runtime unauthorized event ignores spurious 401 when GET user still succeeds`() = runBlocking {
        val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val store = FakeAuthSessionStore(initialToken = "gho_valid", initialUser = cachedUser)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val eventBus = UnauthorizedEventBus()
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val repo = DefaultAuthRepository(
                oauthApi = fakeOAuthApi(),
                apiService = fakeApiService {
                    GitHubUserDto(id = 1, login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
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
    fun `runtime unauthorized event preserves session when GET user verification fails with IOException`() = runBlocking {
        val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val store = FakeAuthSessionStore(initialToken = "gho_valid", initialUser = cachedUser)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val eventBus = UnauthorizedEventBus()
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var networkDown = false

        try {
            val repo = DefaultAuthRepository(
                oauthApi = fakeOAuthApi(),
                apiService = fakeApiService {
                    if (networkDown) throw IOException("Temporary network error")
                    GitHubUserDto(id = 1, login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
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

            networkDown = true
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
    fun `restoreSession keeps token and transitions to retryable Error on IOException when cachedUser is null`() = runBlocking {
        val store = FakeAuthSessionStore(initialToken = "ghp_valid", initialUser = null)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val repo = DefaultAuthRepository(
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
            assertTrue("Expected AuthState.Error but got ${repo.authState.value}", repo.authState.value is AuthState.Error)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun `PKCE session survives process death via AuthSessionStore and clears immediately on callback`() = runBlocking {
        val store = FakeAuthSessionStore(initialToken = null, initialUser = null)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var now = 1_000_000L

        val oauthApi = Lazy {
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
        val apiService = fakeApiService {
            GitHubUserDto(id = 7, login = "pkce-user", name = "PKCE User", avatarUrl = "https://example/p.png")
        }

        try {
            val firstInstance = DefaultAuthRepository(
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
            val secondInstance = DefaultAuthRepository(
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
    fun `PKCE session expires after 10 minutes and signOut clears persisted PKCE session`() = runBlocking {
        val store = FakeAuthSessionStore(initialToken = null, initialUser = null)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var now = 2_000_000L

        try {
            val repo = DefaultAuthRepository(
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
    fun `completePkceCallback with no pending session does not disrupt active SignedIn session`() = runBlocking {
        val signedInUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val store = FakeAuthSessionStore(initialToken = "ghp_active_token", initialUser = signedInUser)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val repo = DefaultAuthRepository(
                oauthApi = fakeOAuthApi(),
                apiService = fakeApiService {
                    GitHubUserDto(id = 1, login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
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
    fun `completePkceCallback with mismatched state preserves active session and pending PKCE session`() = runBlocking {
        val signedInUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val store = FakeAuthSessionStore(initialToken = "ghp_active_token", initialUser = signedInUser)
        val refreshCount = AtomicInteger(0)
        val clearLocalCount = AtomicInteger(0)
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var now = 3_000_000L

        try {
            val repo = DefaultAuthRepository(
                oauthApi = fakeOAuthApi(),
                apiService = fakeApiService {
                    GitHubUserDto(id = 1, login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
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
    fun `buildPkceAuthUri catches keystore errors and transitions to AuthState Error`() = runBlocking {
        val throwingStore = object : AuthSessionStore {
            override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
            override val cachedUserFlow: Flow<GitHubUser?> = MutableStateFlow(null)
            override suspend fun getAccessToken(): String? = null
            override suspend fun setAccessToken(token: String?) = Unit
            override suspend fun setOAuthClientId(clientId: String?) = Unit
            override suspend fun setCachedUser(user: GitHubUser?) = Unit
            override suspend fun getPendingPkceSession(): PendingPkceSession? = null
            override suspend fun setPendingPkceSession(session: PendingPkceSession?) {
                throw IllegalStateException("Keystore unavailable")
            }
            override suspend fun clearAuthSession() = Unit
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val repo = DefaultAuthRepository(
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
    fun `restoreSession skips getAccessToken when fast snapshot has no credentials`() = runBlocking {
        var tokenReads = 0
        val fastSignedOutStore = object : AuthSessionStore {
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
            val repo = DefaultAuthRepository(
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
    fun `restoreSession unblocks SignedIn from fast snapshot before getAccessToken runs`() = runBlocking {
        val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        var stateObservedDuringTokenRead: AuthState? = null
        lateinit var repoRef: DefaultAuthRepository
        val fastSignedInStore = object : AuthSessionStore {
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
            repoRef = DefaultAuthRepository(
                oauthApi = fakeOAuthApi(),
                apiService = fakeApiService {
                    GitHubUserDto(id = 1, login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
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
}
