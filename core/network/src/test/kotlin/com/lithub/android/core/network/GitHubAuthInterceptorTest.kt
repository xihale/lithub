package com.lithub.android.core.network

import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.TokenProvider
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class GitHubAuthInterceptorTest {
    private class FakeTokenProvider(
        private val token: String?,
    ) : TokenProvider {
        override suspend fun getAccessToken(): String? = token

        override fun getCachedAccessToken(): String? = token

        override fun isTokenCacheReady(): Boolean = true
    }

    private class FakeChain(
        private val initialRequest: Request,
        private val responseCode: Int,
        private val finalResponseRequest: Request? = null,
    ) : StubInterceptorChain() {
        var proceededRequest: Request? = null
            private set

        override fun request(): Request = initialRequest

        override fun proceed(request: Request): Response {
            proceededRequest = request
            return Response
                .Builder()
                .request(finalResponseRequest ?: request)
                .protocol(Protocol.HTTP_1_1)
                .code(responseCode)
                .message(if (responseCode == 401) "Unauthorized" else "OK")
                .body("{}".toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    @Test
    fun `debounces repeated 401 notifications within window and allows after window`() =
        runBlocking {
            var nowMs = 5_000L
            val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { nowMs })

            val first =
                async(start = CoroutineStart.UNDISPATCHED) {
                    withTimeoutOrNull(500L) { eventBus.events.first() }
                }
            eventBus.notifyUnauthorized()
            assertNotNull(first.await())

            nowMs += 500L
            val second =
                async(start = CoroutineStart.UNDISPATCHED) {
                    withTimeoutOrNull(150L) { eventBus.events.first() }
                }
            eventBus.notifyUnauthorized()
            assertNull(second.await())

            nowMs += 2_000L
            val third =
                async(start = CoroutineStart.UNDISPATCHED) {
                    withTimeoutOrNull(500L) { eventBus.events.first() }
                }
            eventBus.notifyUnauthorized()
            assertNotNull(third.await())
        }

    @Test
    fun `preserves custom Accept header and sets default when absent`() {
        val interceptor =
            GitHubAuthInterceptor(
                tokenProvider = FakeTokenProvider("ghp_valid"),
            )

        val customAcceptChain =
            FakeChain(
                initialRequest =
                    Request
                        .Builder()
                        .url("https://api.github.com/search/code?q=test")
                        .header("Accept", "application/vnd.github.text-match+json")
                        .build(),
                responseCode = 200,
            )
        interceptor.intercept(customAcceptChain)
        assertEquals(
            "application/vnd.github.text-match+json",
            customAcceptChain.proceededRequest?.header("Accept"),
        )

        val defaultAcceptChain =
            FakeChain(
                initialRequest =
                    Request
                        .Builder()
                        .url("https://api.github.com/user")
                        .build(),
                responseCode = 200,
            )
        interceptor.intercept(defaultAcceptChain)
        assertEquals(
            "application/vnd.github+json",
            defaultAcceptChain.proceededRequest?.header("Accept"),
        )
    }

    @Test
    fun `updates cached Authorization header when token rotates or clears`() {
        var currentToken: String? = "  ghp_first_token  "
        val dynamicProvider =
            object : TokenProvider {
                override suspend fun getAccessToken(): String? = currentToken

                override fun getCachedAccessToken(): String? = currentToken

                override fun isTokenCacheReady(): Boolean = true
            }
        val interceptor =
            GitHubAuthInterceptor(
                tokenProvider = dynamicProvider,
            )

        val firstChain = FakeChain(Request.Builder().url("https://api.github.com/user").build(), 200)
        interceptor.intercept(firstChain)
        assertEquals("Bearer ghp_first_token", firstChain.proceededRequest?.header("Authorization"))

        val secondChain = FakeChain(Request.Builder().url("https://api.github.com/user").build(), 200)
        interceptor.intercept(secondChain)
        assertEquals("Bearer ghp_first_token", secondChain.proceededRequest?.header("Authorization"))

        currentToken = "ghp_second_token"
        val rotatedChain = FakeChain(Request.Builder().url("https://api.github.com/user").build(), 200)
        interceptor.intercept(rotatedChain)
        assertEquals("Bearer ghp_second_token", rotatedChain.proceededRequest?.header("Authorization"))

        currentToken = null
        val clearedChain = FakeChain(Request.Builder().url("https://api.github.com/user").build(), 200)
        interceptor.intercept(clearedChain)
        assertNull(clearedChain.proceededRequest?.header("Authorization"))
    }

    @Test
    fun `only attaches Authorization header to https api_github_com requests`() {
        val interceptor =
            GitHubAuthInterceptor(
                tokenProvider = FakeTokenProvider("ghp_sensitive_token"),
            )

        val blockedUrls =
            listOf(
                "https://evil.example.com/user",
                "https://api.github.com.evil.com/user",
                "https://github.com/user",
                "http://api.github.com/user",
            )
        for (url in blockedUrls) {
            val chain = FakeChain(Request.Builder().url(url).build(), 401)
            interceptor.intercept(chain)
            assertNull("Must not attach Authorization to $url", chain.proceededRequest?.header("Authorization"))
        }

        val allowedChain = FakeChain(Request.Builder().url("https://api.github.com/user").build(), 200)
        interceptor.intercept(allowedChain)
        assertEquals("Bearer ghp_sensitive_token", allowedChain.proceededRequest?.header("Authorization"))
    }

    @Test
    fun `allows configured HTTPS GHES host and strips Authorization from arbitrary third-party hosts`() {
        val ghesEndpoint =
            object : GitHubEndpointProvider {
                override val host: String = "git.corp.example"
                override val apiBaseUrl: String = "https://git.corp.example/api/v3/"
                override val webBaseUrl: String = "https://git.corp.example/"
                override val allowedApiHost: String = "git.corp.example"
            }
        val interceptor =
            GitHubAuthInterceptor(
                tokenProvider = FakeTokenProvider("ghp_enterprise_secret"),
                endpointProvider = ghesEndpoint,
            )

        val ghesChain =
            FakeChain(
                Request.Builder().url("https://git.corp.example/api/v3/user").build(),
                200,
            )
        interceptor.intercept(ghesChain)
        assertEquals("Bearer ghp_enterprise_secret", ghesChain.proceededRequest?.header("Authorization"))

        val httpGhesChain =
            FakeChain(
                Request
                    .Builder()
                    .url("http://git.corp.example/api/v3/user")
                    .header("Authorization", "Bearer leaked_header")
                    .build(),
                200,
            )
        interceptor.intercept(httpGhesChain)
        assertNull(httpGhesChain.proceededRequest?.header("Authorization"))

        val thirdPartyChain =
            FakeChain(
                Request
                    .Builder()
                    .url("https://thirdparty.example.com/hook")
                    .header("Authorization", "Bearer leaked_header")
                    .build(),
                200,
            )
        interceptor.intercept(thirdPartyChain)
        assertNull(thirdPartyChain.proceededRequest?.header("Authorization"))
    }

    @Test
    fun `credential probe removes probe header, tags request, and strips Authorization on HTTP`() {
        val interceptor =
            GitHubAuthInterceptor(
                tokenProvider = FakeTokenProvider("ghp_active_session"),
            )

        val httpsProbeChain =
            FakeChain(
                Request
                    .Builder()
                    .url("https://git.corp.example/api/v3/user")
                    .header(GitHubAuthInterceptor.HEADER_CREDENTIAL_PROBE, "true")
                    .header("Authorization", "Bearer ghp_candidate")
                    .build(),
                200,
            )
        interceptor.intercept(httpsProbeChain)
        assertNull(httpsProbeChain.proceededRequest?.header(GitHubAuthInterceptor.HEADER_CREDENTIAL_PROBE))
        assertEquals("Bearer ghp_candidate", httpsProbeChain.proceededRequest?.header("Authorization"))
        assertNotNull(httpsProbeChain.proceededRequest?.tag(CredentialProbeTag::class.java))

        val httpProbeChain =
            FakeChain(
                Request
                    .Builder()
                    .url("http://git.corp.example/api/v3/user")
                    .header(GitHubAuthInterceptor.HEADER_CREDENTIAL_PROBE, "true")
                    .header("Authorization", "Bearer ghp_candidate")
                    .build(),
                200,
            )
        interceptor.intercept(httpProbeChain)
        assertNull(httpProbeChain.proceededRequest?.header("Authorization"))
        assertNotNull(httpProbeChain.proceededRequest?.tag(CredentialProbeTag::class.java))
    }

    @Test
    fun `concurrent cold-start token resolution coalesces onto a single getAccessToken call`() {
        val getAccessTokenCalls = AtomicInteger(0)
        val cacheReady = AtomicBoolean(false)
        val coldStartProvider =
            object : TokenProvider {
                override suspend fun getAccessToken(): String {
                    getAccessTokenCalls.incrementAndGet()
                    delay(150)
                    cacheReady.set(true)
                    return "gho_cold_start_token"
                }

                override fun getCachedAccessToken(): String? = if (cacheReady.get()) "gho_cold_start_token" else null

                override fun isTokenCacheReady(): Boolean = cacheReady.get()
            }
        val interceptor = GitHubAuthInterceptor(tokenProvider = coldStartProvider)

        val workerCount = 12
        val startGate = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(workerCount)
        try {
            val futures =
                (1..workerCount).map {
                    executor.submit(
                        Callable {
                            startGate.await(5, TimeUnit.SECONDS)
                            val chain = FakeChain(Request.Builder().url("https://api.github.com/user").build(), 200)
                            interceptor.intercept(chain)
                            chain.proceededRequest?.header("Authorization")
                        },
                    )
                }
            startGate.countDown()
            val headers = futures.map { it.get(5, TimeUnit.SECONDS) }
            assertEquals(1, getAccessTokenCalls.get())
            headers.forEach { assertEquals("Bearer gho_cold_start_token", it) }
        } finally {
            executor.shutdownNow()
        }
    }
}
