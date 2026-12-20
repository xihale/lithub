package com.lithub.android.core.network

import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.TokenProvider
import com.lithub.android.core.model.TokenRefreshResult
import com.lithub.android.core.model.TokenRefresher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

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
            return Response.Builder()
                .request(finalResponseRequest ?: request)
                .protocol(Protocol.HTTP_1_1)
                .code(responseCode)
                .message(if (responseCode == 401) "Unauthorized" else "OK")
                .body("{}".toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    @Test
    fun `emits unauthorized event on 401 when Authorization header is present`() = runBlocking {
        var nowMs = 10_000L
        val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { nowMs })
        val interceptor = GitHubAuthInterceptor(
            tokenProvider = FakeTokenProvider("ghp_expired_token"),
            unauthorizedEventBus = eventBus,
        )

        val collected = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(1_000L) { eventBus.events.first() }
        }
        val chain = FakeChain(
            initialRequest = Request.Builder().url("https://api.github.com/user").build(),
            responseCode = 401,
        )

        interceptor.intercept(chain)

        assertEquals("Bearer ghp_expired_token", chain.proceededRequest?.header("Authorization"))
        assertNotNull(collected.await())
    }

    @Test
    fun `does not emit unauthorized event on 401 without Authorization header`() = runBlocking {
        val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L })
        val interceptor = GitHubAuthInterceptor(
            tokenProvider = FakeTokenProvider(null),
            unauthorizedEventBus = eventBus,
        )

        val collected = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(150L) { eventBus.events.first() }
        }
        val chain = FakeChain(
            initialRequest = Request.Builder().url("https://api.github.com/user").build(),
            responseCode = 401,
        )

        interceptor.intercept(chain)

        assertNull(chain.proceededRequest?.header("Authorization"))
        assertNull(collected.await())
    }

    @Test
    fun `debounces repeated 401 notifications within window and allows after window`() = runBlocking {
        var nowMs = 5_000L
        val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { nowMs })

        val first = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(500L) { eventBus.events.first() }
        }
        eventBus.notifyUnauthorized()
        assertNotNull(first.await())

        nowMs += 500L
        val second = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(150L) { eventBus.events.first() }
        }
        eventBus.notifyUnauthorized()
        assertNull(second.await())

        nowMs += 2_000L
        val third = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(500L) { eventBus.events.first() }
        }
        eventBus.notifyUnauthorized()
        assertNotNull(third.await())
    }

    @Test
    fun `preserves custom Accept header and sets default when absent`() {
        val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L })
        val interceptor = GitHubAuthInterceptor(
            tokenProvider = FakeTokenProvider("ghp_valid"),
            unauthorizedEventBus = eventBus,
        )

        val customAcceptChain = FakeChain(
            initialRequest = Request.Builder()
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

        val defaultAcceptChain = FakeChain(
            initialRequest = Request.Builder()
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
        val dynamicProvider = object : TokenProvider {
            override suspend fun getAccessToken(): String? = currentToken
            override fun getCachedAccessToken(): String? = currentToken
            override fun isTokenCacheReady(): Boolean = true
        }
        val interceptor = GitHubAuthInterceptor(
            tokenProvider = dynamicProvider,
            unauthorizedEventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L }),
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
    fun `only attaches Authorization header to https api_github_com requests`() = runBlocking {
        val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L })
        val interceptor = GitHubAuthInterceptor(
            tokenProvider = FakeTokenProvider("ghp_sensitive_token"),
            unauthorizedEventBus = eventBus,
        )

        val blockedUrls = listOf(
            "https://evil.example.com/user",
            "https://api.github.com.evil.com/user",
            "https://github.com/user",
            "http://api.github.com/user",
        )
        for (url in blockedUrls) {
            val collected = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeoutOrNull(100L) { eventBus.events.first() }
            }
            val chain = FakeChain(Request.Builder().url(url).build(), 401)
            interceptor.intercept(chain)
            assertNull("Must not attach Authorization to $url", chain.proceededRequest?.header("Authorization"))
            assertNull("Must not emit unauthorized event for non-GitHub-API $url", collected.await())
        }

        val allowedChain = FakeChain(Request.Builder().url("https://api.github.com/user").build(), 200)
        interceptor.intercept(allowedChain)
        assertEquals("Bearer ghp_sensitive_token", allowedChain.proceededRequest?.header("Authorization"))
    }

    @Test
    fun `allows configured HTTPS GHES host and strips Authorization from arbitrary third-party hosts`() {
        val ghesEndpoint = object : GitHubEndpointProvider {
            override val host: String = "git.corp.example"
            override val apiBaseUrl: String = "https://git.corp.example/api/v3/"
            override val webBaseUrl: String = "https://git.corp.example/"
            override val allowedApiHost: String = "git.corp.example"
        }
        val interceptor = GitHubAuthInterceptor(
            tokenProvider = FakeTokenProvider("ghp_enterprise_secret"),
            unauthorizedEventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L }),
            endpointProvider = ghesEndpoint,
        )

        val ghesChain = FakeChain(
            Request.Builder().url("https://git.corp.example/api/v3/user").build(),
            200,
        )
        interceptor.intercept(ghesChain)
        assertEquals("Bearer ghp_enterprise_secret", ghesChain.proceededRequest?.header("Authorization"))

        val httpGhesChain = FakeChain(
            Request.Builder()
                .url("http://git.corp.example/api/v3/user")
                .header("Authorization", "Bearer leaked_header")
                .build(),
            200,
        )
        interceptor.intercept(httpGhesChain)
        assertNull(httpGhesChain.proceededRequest?.header("Authorization"))

        val thirdPartyChain = FakeChain(
            Request.Builder()
                .url("https://thirdparty.example.com/hook")
                .header("Authorization", "Bearer leaked_header")
                .build(),
            200,
        )
        interceptor.intercept(thirdPartyChain)
        assertNull(thirdPartyChain.proceededRequest?.header("Authorization"))
    }

    @Test
    fun `does not emit unauthorized event when 401 comes from cross-host redirect target`() = runBlocking {
        val eventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L })
        val interceptor = GitHubAuthInterceptor(
            tokenProvider = FakeTokenProvider("gho_valid_token"),
            unauthorizedEventBus = eventBus,
        )

        val collected = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(150L) { eventBus.events.first() }
        }
        val redirectedRequest = Request.Builder()
            .url("https://pipelinesghubeus1.actions.githubusercontent.com/logs/123?sig=expired")
            .build()
        val chain = FakeChain(
            initialRequest = Request.Builder()
                .url("https://api.github.com/repos/octocat/hello/actions/jobs/123/logs")
                .build(),
            responseCode = 401,
            finalResponseRequest = redirectedRequest,
        )

        interceptor.intercept(chain)

        assertEquals("Bearer gho_valid_token", chain.proceededRequest?.header("Authorization"))
        assertNull("Redirected 401 from external host must not clear GitHub session", collected.await())
    }

    @Test
    fun `retries once with refreshed token when TokenRefresher returns Refreshed on 401`() = runBlocking {
        var currentToken: String? = "ghu_expired"
        var refreshCalls = 0
        val tokenProvider = object : TokenProvider {
            override suspend fun getAccessToken(): String? = currentToken
            override fun getCachedAccessToken(): String? = currentToken
            override fun isTokenCacheReady(): Boolean = true
        }
        val refresher = object : TokenRefresher {
            override suspend fun refreshOnUnauthorized(failedToken: String?): TokenRefreshResult {
                refreshCalls++
                assertEquals("ghu_expired", failedToken)
                currentToken = "ghu_refreshed"
                return TokenRefreshResult.Refreshed
            }

            override suspend fun refreshIfExpiringSoon(): TokenRefreshResult = TokenRefreshResult.Refreshed
        }
        val interceptor = GitHubAuthInterceptor(
            tokenProvider = tokenProvider,
            unauthorizedEventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L }),
            tokenRefresher = refresher,
        )

        val requests = mutableListOf<Request>()
        val chain = object : StubInterceptorChain() {
            override fun request(): Request = Request.Builder().url("https://api.github.com/user").build()
            override fun proceed(request: Request): Response {
                requests += request
                val code = if (request.header("Authorization") == "Bearer ghu_refreshed") 200 else 401
                return Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code == 200) "OK" else "Unauthorized")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
        }

        val response = interceptor.intercept(chain)
        assertEquals(200, response.code)
        assertEquals(1, refreshCalls)
        assertEquals(2, requests.size)
        assertEquals("Bearer ghu_expired", requests[0].header("Authorization"))
        assertEquals("Bearer ghu_refreshed", requests[1].header("Authorization"))
    }

    @Test
    fun `does not retry when TokenRefresher returns TransientFailure on 401`() = runBlocking {
        var refreshCalls = 0
        val refresher = object : TokenRefresher {
            override suspend fun refreshOnUnauthorized(failedToken: String?): TokenRefreshResult {
                refreshCalls++
                return TokenRefreshResult.TransientFailure
            }

            override suspend fun refreshIfExpiringSoon(): TokenRefreshResult = TokenRefreshResult.TransientFailure
        }
        val interceptor = GitHubAuthInterceptor(
            tokenProvider = FakeTokenProvider("ghu_expired"),
            unauthorizedEventBus = UnauthorizedEventBus(debounceWindowMs = 2_000L, clockMs = { 10_000L }),
            tokenRefresher = refresher,
        )

        var proceedCalls = 0
        val chain = object : StubInterceptorChain() {
            override fun request(): Request = Request.Builder().url("https://api.github.com/user").build()
            override fun proceed(request: Request): Response {
                proceedCalls++
                return Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(401)
                    .message("Unauthorized")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
        }

        val response = interceptor.intercept(chain)
        assertEquals(401, response.code)
        assertEquals(1, refreshCalls)
        assertEquals(1, proceedCalls)
    }
}
