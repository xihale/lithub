package com.lithub.android.core.data

import com.lithub.android.core.database.AuthSessionStore
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubOAuthApi
import com.lithub.android.core.network.GitHubUserDto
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
        override suspend fun clearAuthSession() {
            clearCount++
            token = null
            cachedUserState.value = null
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
    fun `runtime unauthorized event clears session when SignedIn`() = runBlocking {
        val cachedUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val store = FakeAuthSessionStore(initialToken = "ghp_valid", initialUser = cachedUser)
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

            assertEquals(1, store.clearCount)
            assertEquals(1, clearLocalCount.get())
            assertEquals(AuthState.Error(DefaultAuthRepository.SESSION_EXPIRED_MESSAGE), repo.authState.value)
        } finally {
            testScope.cancel()
        }
    }
}
