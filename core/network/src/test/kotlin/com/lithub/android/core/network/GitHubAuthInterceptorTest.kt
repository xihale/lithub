package com.lithub.android.core.network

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
    ) : Interceptor.Chain {
        var proceededRequest: Request? = null
            private set

        override fun request(): Request = initialRequest

        override fun proceed(request: Request): Response {
            proceededRequest = request
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(responseCode)
                .message(if (responseCode == 401) "Unauthorized" else "OK")
                .body("{}".toResponseBody("application/json".toMediaType()))
                .build()
        }

        override fun connection(): Connection? = null
        override fun call(): Call = throw UnsupportedOperationException()
        override fun connectTimeoutMillis(): Int = 10_000
        override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun readTimeoutMillis(): Int = 10_000
        override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun writeTimeoutMillis(): Int = 10_000
        override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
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
}
