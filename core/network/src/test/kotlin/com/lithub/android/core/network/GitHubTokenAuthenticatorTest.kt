package com.lithub.android.core.network

import com.lithub.android.core.model.TokenProvider
import com.lithub.android.core.model.TokenRefreshResult
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.core.network.di.NetworkModule
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.BufferedSink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class GitHubTokenAuthenticatorTest {
    private class FakeTokenProvider(
        initialToken: String?,
    ) : TokenProvider {
        val tokenRef = AtomicReference(initialToken)

        override suspend fun getAccessToken(): String? = tokenRef.get()

        override fun getCachedAccessToken(): String? = tokenRef.get()

        override fun isTokenCacheReady(): Boolean = true
    }

    private fun build401Response(
        request: Request,
        priorResponse: Response? = null,
    ): Response =
        Response
            .Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .priorResponse(priorResponse)
            .body("{}".toResponseBody("application/json".toMediaType()))
            .build()

    @Test
    fun `emits unauthorized event on 401 when Authorization header is present and no TokenRefresher is bound`() =
        runBlocking {
            val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L })
            val authenticator =
                GitHubTokenAuthenticator(
                    tokenProvider = FakeTokenProvider("ghp_expired_token"),
                    unauthorizedEventBus = eventBus,
                    tokenRefresher = null,
                )

            val collected =
                async(start = CoroutineStart.UNDISPATCHED) {
                    withTimeoutOrNull(1_000L) { eventBus.events.first() }
                }
            val request =
                Request
                    .Builder()
                    .url("https://api.github.com/user")
                    .header("Authorization", "Bearer ghp_expired_token")
                    .build()

            val retry = authenticator.authenticate(route = null, response = build401Response(request))

            assertNull(retry)
            assertNotNull(collected.await())
        }

    @Test
    fun `does not emit unauthorized event on 401 without Authorization header`() =
        runBlocking {
            val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L })
            val authenticator =
                GitHubTokenAuthenticator(
                    tokenProvider = FakeTokenProvider(null),
                    unauthorizedEventBus = eventBus,
                    tokenRefresher = null,
                )

            val collected =
                async(start = CoroutineStart.UNDISPATCHED) {
                    withTimeoutOrNull(150L) { eventBus.events.first() }
                }
            val request =
                Request
                    .Builder()
                    .url("https://api.github.com/user")
                    .build()

            val retry = authenticator.authenticate(route = null, response = build401Response(request))

            assertNull(retry)
            assertNull(collected.await())
        }

    @Test
    fun `does not emit unauthorized event when 401 comes from cross-host redirect or non-HTTPS target`() =
        runBlocking {
            val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L })
            val authenticator =
                GitHubTokenAuthenticator(
                    tokenProvider = FakeTokenProvider("gho_valid_token"),
                    unauthorizedEventBus = eventBus,
                    tokenRefresher = null,
                )

            val blockedUrls =
                listOf(
                    "https://pipelinesghubeus1.actions.githubusercontent.com/logs/123?sig=expired",
                    "http://api.github.com/user",
                    "https://evil.example.com/user",
                )
            for (url in blockedUrls) {
                val collected =
                    async(start = CoroutineStart.UNDISPATCHED) {
                        withTimeoutOrNull(100L) { eventBus.events.first() }
                    }
                val request =
                    Request
                        .Builder()
                        .url(url)
                        .header("Authorization", "Bearer gho_valid_token")
                        .build()
                val retry = authenticator.authenticate(route = null, response = build401Response(request))
                assertNull("Must not retry for disallowed target $url", retry)
                assertNull("Must not emit unauthorized event for disallowed target $url", collected.await())
            }
        }

    @Test
    fun `bypasses 401 refresh and unauthorized event for credential probe requests`() =
        runBlocking {
            val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L })
            val refreshCalls = AtomicInteger(0)
            val refresher =
                object : TokenRefresher {
                    override suspend fun refreshOnUnauthorized(failedToken: String?): TokenRefreshResult {
                        refreshCalls.incrementAndGet()
                        return TokenRefreshResult.Refreshed
                    }

                    override suspend fun refreshIfExpiringSoon(): TokenRefreshResult = TokenRefreshResult.Refreshed
                }
            val authenticator =
                GitHubTokenAuthenticator(
                    tokenProvider = FakeTokenProvider("ghu_active"),
                    unauthorizedEventBus = eventBus,
                    tokenRefresher = refresher,
                )

            val taggedProbeRequest =
                Request
                    .Builder()
                    .url("https://api.github.com/user")
                    .header("Authorization", "Bearer ghp_bad_candidate")
                    .tag(CredentialProbeTag::class.java, CredentialProbeTag)
                    .build()
            assertNull(authenticator.authenticate(route = null, response = build401Response(taggedProbeRequest)))
            assertEquals(0, refreshCalls.get())
        }

    @Test
    fun `retries once with refreshed token and stops after one retry on repeated 401`() {
        val tokenProvider = FakeTokenProvider("ghu_expired")
        val refreshCalls = AtomicInteger(0)
        val refresher =
            object : TokenRefresher {
                override suspend fun refreshOnUnauthorized(failedToken: String?): TokenRefreshResult {
                    refreshCalls.incrementAndGet()
                    assertEquals("ghu_expired", failedToken)
                    tokenProvider.tokenRef.set("ghu_refreshed")
                    return TokenRefreshResult.Refreshed
                }

                override suspend fun refreshIfExpiringSoon(): TokenRefreshResult = TokenRefreshResult.Refreshed
            }
        val authenticator =
            GitHubTokenAuthenticator(
                tokenProvider = tokenProvider,
                unauthorizedEventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L }),
                tokenRefresher = refresher,
            )

        val initialRequest =
            Request
                .Builder()
                .url("https://api.github.com/user")
                .header("Authorization", "Bearer ghu_expired")
                .build()
        val first401 = build401Response(initialRequest)

        val retriedRequest = authenticator.authenticate(route = null, response = first401)
        assertNotNull(retriedRequest)
        assertEquals("Bearer ghu_refreshed", retriedRequest?.header("Authorization"))
        assertEquals(1, refreshCalls.get())

        val second401 = build401Response(retriedRequest!!, priorResponse = first401)
        val secondRetry = authenticator.authenticate(route = null, response = second401)
        assertNull("Must stop after one retry per request", secondRetry)
        assertEquals(1, refreshCalls.get())
    }

    @Test
    fun `does not retry when TokenRefresher returns TransientFailure on 401`() {
        val refreshCalls = AtomicInteger(0)
        val refresher =
            object : TokenRefresher {
                override suspend fun refreshOnUnauthorized(failedToken: String?): TokenRefreshResult {
                    refreshCalls.incrementAndGet()
                    return TokenRefreshResult.TransientFailure
                }

                override suspend fun refreshIfExpiringSoon(): TokenRefreshResult = TokenRefreshResult.TransientFailure
            }
        val authenticator =
            GitHubTokenAuthenticator(
                tokenProvider = FakeTokenProvider("ghu_expired"),
                unauthorizedEventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L }),
                tokenRefresher = refresher,
            )

        val request =
            Request
                .Builder()
                .url("https://api.github.com/user")
                .header("Authorization", "Bearer ghu_expired")
                .build()
        val retry = authenticator.authenticate(route = null, response = build401Response(request))
        assertNull(retry)
        assertEquals(1, refreshCalls.get())
    }

    @Test
    fun `does not retry one-shot request body even when TokenRefresher returns Refreshed`() {
        val tokenProvider = FakeTokenProvider("ghu_expired")
        val refreshCalls = AtomicInteger(0)
        val refresher =
            object : TokenRefresher {
                override suspend fun refreshOnUnauthorized(failedToken: String?): TokenRefreshResult {
                    refreshCalls.incrementAndGet()
                    tokenProvider.tokenRef.set("ghu_refreshed")
                    return TokenRefreshResult.Refreshed
                }

                override suspend fun refreshIfExpiringSoon(): TokenRefreshResult = TokenRefreshResult.Refreshed
            }
        val authenticator =
            GitHubTokenAuthenticator(
                tokenProvider = tokenProvider,
                unauthorizedEventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L }),
                tokenRefresher = refresher,
            )

        val oneShotBody =
            object : RequestBody() {
                override fun contentType(): MediaType = "application/json".toMediaType()

                override fun isOneShot(): Boolean = true

                override fun writeTo(sink: BufferedSink) {
                    sink.writeUtf8("{}")
                }
            }
        val request =
            Request
                .Builder()
                .url("https://api.github.com/user")
                .header("Authorization", "Bearer ghu_expired")
                .post(oneShotBody)
                .build()

        val retry = authenticator.authenticate(route = null, response = build401Response(request))
        assertNull(retry)
        assertEquals(1, refreshCalls.get())
    }

    @Test
    fun `skips refresh when cached access token already differs from failed token`() {
        val tokenProvider = FakeTokenProvider("ghu_already_rotated")
        val refreshCalls = AtomicInteger(0)
        val refresher =
            object : TokenRefresher {
                override suspend fun refreshOnUnauthorized(failedToken: String?): TokenRefreshResult {
                    refreshCalls.incrementAndGet()
                    return TokenRefreshResult.Refreshed
                }

                override suspend fun refreshIfExpiringSoon(): TokenRefreshResult = TokenRefreshResult.Refreshed
            }
        val authenticator =
            GitHubTokenAuthenticator(
                tokenProvider = tokenProvider,
                unauthorizedEventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L }),
                tokenRefresher = refresher,
            )

        val request =
            Request
                .Builder()
                .url("https://api.github.com/user")
                .header("Authorization", "Bearer ghu_stale")
                .build()
        val retry = authenticator.authenticate(route = null, response = build401Response(request))
        assertNotNull(retry)
        assertEquals("Bearer ghu_already_rotated", retry?.header("Authorization"))
        assertEquals(0, refreshCalls.get())
    }

    @Test
    fun `20 parallel 401 responses coalesce into one OAuth refresh call within a single round trip`() {
        val tokenProvider = FakeTokenProvider("ghu_expired")
        val refreshCalls = AtomicInteger(0)
        val refreshDelayMs = 200L
        val refresher =
            object : TokenRefresher {
                override suspend fun refreshOnUnauthorized(failedToken: String?): TokenRefreshResult {
                    refreshCalls.incrementAndGet()
                    delay(refreshDelayMs)
                    tokenProvider.tokenRef.set("ghu_rotated")
                    return TokenRefreshResult.Refreshed
                }

                override suspend fun refreshIfExpiringSoon(): TokenRefreshResult = TokenRefreshResult.Refreshed
            }
        val authenticator =
            GitHubTokenAuthenticator(
                tokenProvider = tokenProvider,
                unauthorizedEventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L }),
                tokenRefresher = refresher,
            )

        val concurrency = 20
        val startGate = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(concurrency)
        try {
            val futures =
                (1..concurrency).map { idx ->
                    executor.submit(
                        Callable {
                            startGate.await(5, TimeUnit.SECONDS)
                            val request =
                                Request
                                    .Builder()
                                    .url("https://api.github.com/repos/octocat/repo-$idx")
                                    .header("Authorization", "Bearer ghu_expired")
                                    .build()
                            authenticator.authenticate(route = null, response = build401Response(request))
                        },
                    )
                }

            val startNs = System.nanoTime()
            startGate.countDown()
            val retriedRequests = futures.map { it.get(5, TimeUnit.SECONDS) }
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)

            assertEquals("Expected exactly 1 OAuth refresh call for 20 parallel 401s", 1, refreshCalls.get())
            retriedRequests.forEach { retried ->
                assertNotNull(retried)
                assertEquals("Bearer ghu_rotated", retried?.header("Authorization"))
            }
            assertTrue(
                "Expected 20 coalesced 401s to finish within ~1 refresh round trip (< 1500 ms), took ${elapsedMs}ms",
                elapsedMs < 1_500L,
            )
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `oauthClient call timeout constant is bounded to 10 seconds`() {
        assertEquals(10L, NetworkModule.OAUTH_CALL_TIMEOUT_SECONDS)
    }
}
