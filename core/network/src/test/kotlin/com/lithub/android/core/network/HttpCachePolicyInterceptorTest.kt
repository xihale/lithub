package com.lithub.android.core.network

import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

class HttpCachePolicyInterceptorTest {

    @Test
    fun `normal GET request leaves Cache-Control untouched`() {
        val controller = HttpCacheController()
        val interceptor = HttpCachePolicyInterceptor(controller)
        val seenRequests = mutableListOf<Request>()

        val response = interceptor.intercept(
            fakeChain(Request.Builder().url("https://api.github.com/user/repos").build()) { req ->
                seenRequests += req
                okResponse(req)
            },
        )

        assertEquals(200, response.code)
        assertEquals(1, seenRequests.size)
        assertNull(seenRequests.first().header("Cache-Control"))
    }

    @Test
    fun `force refresh scope adds Cache-Control no-cache and restores after exit`() = runBlocking {
        val controller = HttpCacheController()
        val interceptor = HttpCachePolicyInterceptor(controller)
        val seenRequests = mutableListOf<Request>()

        controller.withForceRefresh {
            assertTrue(controller.isForceRefreshActive)
            interceptor.intercept(
                fakeChain(Request.Builder().url("https://api.github.com/notifications").build()) { req ->
                    seenRequests += req
                    okResponse(req)
                },
            )
        }

        assertFalse(controller.isForceRefreshActive)
        assertTrue(seenRequests.first().cacheControl.noCache)

        interceptor.intercept(
            fakeChain(Request.Builder().url("https://api.github.com/notifications").build()) { req ->
                seenRequests += req
                okResponse(req)
            },
        )
        assertFalse(seenRequests[1].cacheControl.noCache)
    }

    @Test
    fun `offline IOException falls back to only-if-cached stale response`() {
        val controller = HttpCacheController()
        val interceptor = HttpCachePolicyInterceptor(controller)
        val seenRequests = mutableListOf<Request>()

        val response = interceptor.intercept(
            fakeChain(Request.Builder().url("https://api.github.com/repos/square/okhttp").build()) { req ->
                seenRequests += req
                if (seenRequests.size == 1) {
                    throw IOException("Network unreachable")
                }
                okResponse(req, body = """{"cached":true}""")
            },
        )

        assertEquals(200, response.code)
        assertEquals(2, seenRequests.size)
        assertTrue(seenRequests[1].cacheControl.onlyIfCached)
        assertTrue(seenRequests[1].cacheControl.maxStaleSeconds > 0)
    }

    @Test
    fun `offline IOException rethrows when stale cache misses with 504`() {
        val controller = HttpCacheController()
        val interceptor = HttpCachePolicyInterceptor(controller)

        try {
            interceptor.intercept(
                fakeChain(Request.Builder().url("https://api.github.com/repos/square/okhttp").build()) { req ->
                    if (!req.cacheControl.onlyIfCached) {
                        throw IOException("Offline")
                    }
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(504)
                        .message("Unsatisfiable Request (only-if-cached)")
                        .body("".toResponseBody("text/plain".toMediaType()))
                        .build()
                },
            )
            fail("Expected IOException to be rethrown on 504 cache miss")
        } catch (expected: IOException) {
            assertEquals("Offline", expected.message)
        }
    }

    private fun okResponse(request: Request, body: String = "{}"): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()

    private fun fakeChain(
        request: Request,
        onProceed: (Request) -> Response,
    ): Interceptor.Chain = object : Interceptor.Chain {
        override fun request(): Request = request
        override fun proceed(request: Request): Response = onProceed(request)
        override fun connection(): Connection? = null
        override fun call(): Call = throw UnsupportedOperationException()
        override fun connectTimeoutMillis(): Int = 10_000
        override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun readTimeoutMillis(): Int = 10_000
        override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun writeTimeoutMillis(): Int = 10_000
        override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    }
}
