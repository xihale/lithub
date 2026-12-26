package com.lithub.android

import okhttp3.Authenticator
import okhttp3.Cache
import okhttp3.Call
import okhttp3.Callback
import okhttp3.CertificatePinner
import okhttp3.Connection
import okhttp3.ConnectionPool
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.net.SocketFactory
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager
import kotlin.reflect.KClass

class InFlightImageCoalescerInterceptorTest {
    @Test
    fun `ten concurrent GET requests coalesce into one upstream call without stalling`() {
        val interceptor = LitHubApplication.InFlightImageCoalescerInterceptor()
        val url = "https://avatars.githubusercontent.com/u/1?s=160"
        val payload = ByteArray(1024) { index -> (index % 251).toByte() }
        val upstreamCalls = AtomicInteger(0)
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val requestCount = 10
        val executor = Executors.newFixedThreadPool(requestCount)

        try {
            val futures =
                (0 until requestCount).map {
                    executor.submit<Pair<Int, ByteArray>> {
                        val response =
                            interceptor.intercept(
                                fakeChain(Request.Builder().url(url).build()) { req ->
                                    upstreamCalls.incrementAndGet()
                                    leaderEntered.countDown()
                                    assertTrue(
                                        "Timed out waiting to release leader",
                                        releaseLeader.await(5, TimeUnit.SECONDS),
                                    )
                                    okImageResponse(req, payload)
                                },
                            )
                        response.use { res ->
                            res.code to res.body.bytes()
                        }
                    }
                }

            assertTrue("Leader did not enter chain.proceed", leaderEntered.await(5, TimeUnit.SECONDS))
            // Give follower threads time to register against the leader future.
            Thread.sleep(100)
            releaseLeader.countDown()

            val results = futures.map { it.get(5, TimeUnit.SECONDS) }
            assertEquals(1, upstreamCalls.get())
            results.forEach { (code, bytes) ->
                assertEquals(200, code)
                assertArrayEquals(payload, bytes)
            }
            assertEquals(0, interceptor.inFlightCount())
        } finally {
            releaseLeader.countDown()
            executor.shutdownNow()
        }
    }

    @Test
    fun `leader failure wakes followers for safe fallback and cleans up map`() {
        val interceptor = LitHubApplication.InFlightImageCoalescerInterceptor()
        val url = "https://avatars.githubusercontent.com/u/2?s=160"
        val fallbackBody = "fallback-image".toByteArray()
        val upstreamCalls = AtomicInteger(0)
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)

        try {
            val leaderFuture =
                executor.submit<Result<Response>> {
                    runCatching {
                        interceptor.intercept(
                            fakeChain(Request.Builder().url(url).build()) { _ ->
                                upstreamCalls.incrementAndGet()
                                leaderEntered.countDown()
                                assertTrue(releaseLeader.await(5, TimeUnit.SECONDS))
                                throw IOException("Upstream failure")
                            },
                        )
                    }
                }

            assertTrue(leaderEntered.await(5, TimeUnit.SECONDS))

            val followerFuture =
                executor.submit<Pair<Int, ByteArray>> {
                    val response =
                        interceptor.intercept(
                            fakeChain(Request.Builder().url(url).build()) { req ->
                                upstreamCalls.incrementAndGet()
                                okImageResponse(req, fallbackBody)
                            },
                        )
                    response.use { it.code to it.body.bytes() }
                }

            Thread.sleep(100)
            releaseLeader.countDown()

            val leaderResult = leaderFuture.get(5, TimeUnit.SECONDS)
            assertTrue(leaderResult.isFailure)
            assertTrue(leaderResult.exceptionOrNull() is IOException)

            val (followerCode, followerBytes) = followerFuture.get(5, TimeUnit.SECONDS)
            assertEquals(200, followerCode)
            assertArrayEquals(fallbackBody, followerBytes)
            assertEquals(2, upstreamCalls.get())
            assertEquals(0, interceptor.inFlightCount())
        } finally {
            releaseLeader.countDown()
            executor.shutdownNow()
        }
    }

    @Test
    fun `non-200 leader response causes followers to fall back and cleans up map`() {
        val interceptor = LitHubApplication.InFlightImageCoalescerInterceptor()
        val url = "https://avatars.githubusercontent.com/u/3?s=160"
        val fallbackBody = "recovered-image".toByteArray()
        val upstreamCalls = AtomicInteger(0)
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)

        try {
            val leaderFuture =
                executor.submit<Int> {
                    val response =
                        interceptor.intercept(
                            fakeChain(Request.Builder().url(url).build()) { req ->
                                upstreamCalls.incrementAndGet()
                                leaderEntered.countDown()
                                assertTrue(releaseLeader.await(5, TimeUnit.SECONDS))
                                Response
                                    .Builder()
                                    .request(req)
                                    .protocol(Protocol.HTTP_1_1)
                                    .code(404)
                                    .message("Not Found")
                                    .body("missing".toResponseBody("text/plain".toMediaType()))
                                    .build()
                            },
                        )
                    response.use { it.code }
                }

            assertTrue(leaderEntered.await(5, TimeUnit.SECONDS))

            val followerFuture =
                executor.submit<Pair<Int, ByteArray>> {
                    val response =
                        interceptor.intercept(
                            fakeChain(Request.Builder().url(url).build()) { req ->
                                upstreamCalls.incrementAndGet()
                                okImageResponse(req, fallbackBody)
                            },
                        )
                    response.use { it.code to it.body.bytes() }
                }

            Thread.sleep(100)
            releaseLeader.countDown()

            assertEquals(404, leaderFuture.get(5, TimeUnit.SECONDS))
            val (followerCode, followerBytes) = followerFuture.get(5, TimeUnit.SECONDS)
            assertEquals(200, followerCode)
            assertArrayEquals(fallbackBody, followerBytes)
            assertEquals(2, upstreamCalls.get())
            assertEquals(0, interceptor.inFlightCount())
        } finally {
            releaseLeader.countDown()
            executor.shutdownNow()
        }
    }

    @Test
    fun `payload larger than MAX_SHARED_IMAGE_BYTES falls back without sharing and cleans up map`() {
        val interceptor = LitHubApplication.InFlightImageCoalescerInterceptor()
        val url = "https://avatars.githubusercontent.com/u/4?s=160"
        val oversizedPayload = ByteArray(LitHubApplication.MAX_SHARED_IMAGE_BYTES + 1) { 0x2A }
        val upstreamCalls = AtomicInteger(0)
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)

        try {
            val leaderFuture =
                executor.submit<Int> {
                    val response =
                        interceptor.intercept(
                            fakeChain(Request.Builder().url(url).build()) { req ->
                                upstreamCalls.incrementAndGet()
                                leaderEntered.countDown()
                                assertTrue(releaseLeader.await(5, TimeUnit.SECONDS))
                                okImageResponse(req, oversizedPayload)
                            },
                        )
                    response.use { it.body.bytes().size }
                }

            assertTrue(leaderEntered.await(5, TimeUnit.SECONDS))

            val followerFuture =
                executor.submit<Int> {
                    val response =
                        interceptor.intercept(
                            fakeChain(Request.Builder().url(url).build()) { req ->
                                upstreamCalls.incrementAndGet()
                                okImageResponse(req, oversizedPayload)
                            },
                        )
                    response.use { it.body.bytes().size }
                }

            Thread.sleep(100)
            releaseLeader.countDown()

            assertEquals(oversizedPayload.size, leaderFuture.get(5, TimeUnit.SECONDS))
            assertEquals(oversizedPayload.size, followerFuture.get(5, TimeUnit.SECONDS))
            assertEquals(2, upstreamCalls.get())
            assertEquals(0, interceptor.inFlightCount())
        } finally {
            releaseLeader.countDown()
            executor.shutdownNow()
        }
    }

    @Test
    fun `interrupted follower restores interrupt status and falls back safely`() {
        val interceptor = LitHubApplication.InFlightImageCoalescerInterceptor()
        val url = "https://avatars.githubusercontent.com/u/5?s=160"
        val leaderBody = "leader-body".toByteArray()
        val fallbackBody = "interrupted-fallback".toByteArray()
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val followerStarted = CountDownLatch(1)
        val followerThreadRef = AtomicReference<Thread>()
        val followerInterruptedAfterIntercept = AtomicBoolean(false)
        val followerFallbackCalled = AtomicBoolean(false)
        val executor = Executors.newFixedThreadPool(2)

        try {
            val leaderFuture =
                executor.submit<Int> {
                    val response =
                        interceptor.intercept(
                            fakeChain(Request.Builder().url(url).build()) { req ->
                                leaderEntered.countDown()
                                assertTrue(releaseLeader.await(5, TimeUnit.SECONDS))
                                okImageResponse(req, leaderBody)
                            },
                        )
                    response.use { it.code }
                }

            assertTrue(leaderEntered.await(5, TimeUnit.SECONDS))

            val followerFuture =
                executor.submit<Pair<Int, ByteArray>> {
                    followerThreadRef.set(Thread.currentThread())
                    followerStarted.countDown()
                    try {
                        val response =
                            interceptor.intercept(
                                fakeChain(Request.Builder().url(url).build()) { req ->
                                    followerFallbackCalled.set(true)
                                    okImageResponse(req, fallbackBody)
                                },
                            )
                        followerInterruptedAfterIntercept.set(Thread.currentThread().isInterrupted)
                        response.use { it.code to it.body.bytes() }
                    } finally {
                        // Clear interrupt status before returning thread to executor pool.
                        Thread.interrupted()
                    }
                }

            assertTrue(followerStarted.await(5, TimeUnit.SECONDS))
            Thread.sleep(100)
            followerThreadRef.get().interrupt()

            val (followerCode, followerBytes) = followerFuture.get(5, TimeUnit.SECONDS)
            assertEquals(200, followerCode)
            assertArrayEquals(fallbackBody, followerBytes)
            assertTrue("Expected follower fallback to run", followerFallbackCalled.get())
            assertTrue("Expected interrupt flag to be restored", followerInterruptedAfterIntercept.get())

            releaseLeader.countDown()
            assertEquals(200, leaderFuture.get(5, TimeUnit.SECONDS))
            assertEquals(0, interceptor.inFlightCount())
        } finally {
            releaseLeader.countDown()
            executor.shutdownNow()
        }
    }

    @Test
    fun `canceled follower exits without fallback network call`() {
        val interceptor = LitHubApplication.InFlightImageCoalescerInterceptor()
        val url = "https://avatars.githubusercontent.com/u/6?s=160"
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val followerCanceled = AtomicBoolean(false)
        val followerProceedCalled = AtomicBoolean(false)
        val executor = Executors.newFixedThreadPool(2)

        try {
            val leaderFuture =
                executor.submit<Int> {
                    val response =
                        interceptor.intercept(
                            fakeChain(Request.Builder().url(url).build()) { req ->
                                leaderEntered.countDown()
                                assertTrue(releaseLeader.await(5, TimeUnit.SECONDS))
                                okImageResponse(req, "leader".toByteArray())
                            },
                        )
                    response.use { it.code }
                }

            assertTrue(leaderEntered.await(5, TimeUnit.SECONDS))

            val followerFuture =
                executor.submit<Result<Response>> {
                    runCatching {
                        interceptor.intercept(
                            fakeChain(
                                request = Request.Builder().url(url).build(),
                                isCanceled = { followerCanceled.get() },
                                readTimeoutMs = 150,
                            ) { req ->
                                followerProceedCalled.set(true)
                                okImageResponse(req, "should-not-run".toByteArray())
                            },
                        )
                    }
                }

            Thread.sleep(50)
            followerCanceled.set(true)

            val followerResult = followerFuture.get(5, TimeUnit.SECONDS)
            assertTrue("Expected canceled follower to fail with IOException", followerResult.isFailure)
            assertTrue(followerResult.exceptionOrNull() is IOException)
            assertFalse("Canceled follower must not invoke chain.proceed", followerProceedCalled.get())

            releaseLeader.countDown()
            assertEquals(200, leaderFuture.get(5, TimeUnit.SECONDS))
            assertEquals(0, interceptor.inFlightCount())
        } finally {
            releaseLeader.countDown()
            executor.shutdownNow()
        }
    }

    @Test
    fun `authorized and non-GET requests bypass coalescing`() {
        val interceptor = LitHubApplication.InFlightImageCoalescerInterceptor()
        val upstreamCalls = AtomicInteger(0)

        val authResponse =
            interceptor.intercept(
                fakeChain(
                    Request
                        .Builder()
                        .url("https://avatars.githubusercontent.com/u/7?s=160")
                        .header("Authorization", "Bearer secret")
                        .build(),
                ) { req ->
                    upstreamCalls.incrementAndGet()
                    okImageResponse(req, "auth".toByteArray())
                },
            )
        authResponse.close()

        val headResponse =
            interceptor.intercept(
                fakeChain(
                    Request
                        .Builder()
                        .url("https://avatars.githubusercontent.com/u/7?s=160")
                        .head()
                        .build(),
                ) { req ->
                    upstreamCalls.incrementAndGet()
                    okImageResponse(req, ByteArray(0))
                },
            )
        headResponse.close()

        assertEquals(2, upstreamCalls.get())
        assertEquals(0, interceptor.inFlightCount())
    }

    private fun okImageResponse(
        request: Request,
        bytes: ByteArray,
    ): Response =
        Response
            .Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .header("Content-Type", "image/png")
            .body(bytes.toResponseBody("image/png".toMediaType()))
            .build()

    private fun fakeChain(
        request: Request,
        isCanceled: () -> Boolean = { false },
        readTimeoutMs: Int = 5_000,
        onProceed: (Request) -> Response,
    ): Interceptor.Chain =
        object : Interceptor.Chain {
            private val stubCall =
                object : Call {
                    override fun request(): Request = request

                    override fun execute(): Response = throw AssertionError("Unexpected execute()")

                    override fun enqueue(responseCallback: Callback) = throw AssertionError("Unexpected enqueue()")

                    override fun cancel() = Unit

                    override fun isExecuted(): Boolean = false

                    override fun isCanceled(): Boolean = isCanceled()

                    override fun timeout(): Timeout = Timeout.NONE

                    override fun clone(): Call = this

                    override fun addEventListener(eventListener: EventListener) = Unit

                    override fun <T : Any> tag(type: KClass<T>): T? = null

                    override fun <T> tag(type: Class<out T>): T? = null

                    override fun <T : Any> tag(
                        type: KClass<T>,
                        computeIfAbsent: () -> T,
                    ): T = computeIfAbsent()

                    override fun <T : Any> tag(
                        type: Class<T>,
                        computeIfAbsent: () -> T,
                    ): T = computeIfAbsent()
                }

            override fun request(): Request = request

            override fun proceed(request: Request): Response = onProceed(request)

            override fun connection(): Connection? = null

            override fun call(): Call = stubCall

            override fun connectTimeoutMillis(): Int = 5_000

            override fun withConnectTimeout(
                timeout: Int,
                unit: TimeUnit,
            ): Interceptor.Chain = this

            override fun readTimeoutMillis(): Int = readTimeoutMs

            override fun withReadTimeout(
                timeout: Int,
                unit: TimeUnit,
            ): Interceptor.Chain = this

            override fun writeTimeoutMillis(): Int = 5_000

            override fun withWriteTimeout(
                timeout: Int,
                unit: TimeUnit,
            ): Interceptor.Chain = this

            override val followSslRedirects: Boolean get() = true
            override val followRedirects: Boolean get() = true
            override val dns: Dns get() = Dns.SYSTEM
            override val socketFactory: SocketFactory get() = SocketFactory.getDefault()
            override val retryOnConnectionFailure: Boolean get() = true
            override val authenticator: Authenticator get() = Authenticator.NONE
            override val cookieJar: CookieJar get() = CookieJar.NO_COOKIES
            override val cache: Cache? get() = null
            override val proxy: Proxy? get() = null
            override val proxySelector: ProxySelector get() = ProxySelector.getDefault()
            override val proxyAuthenticator: Authenticator get() = Authenticator.NONE
            override val sslSocketFactoryOrNull: SSLSocketFactory? get() = null
            override val x509TrustManagerOrNull: X509TrustManager? get() = null
            override val hostnameVerifier: HostnameVerifier get() = HostnameVerifier { _, _ -> true }
            override val certificatePinner: CertificatePinner get() = CertificatePinner.DEFAULT
            override val connectionPool: ConnectionPool get() = ConnectionPool()
            override val eventListener: EventListener get() = EventListener.NONE

            override fun withDns(dns: Dns): Interceptor.Chain = this

            override fun withSocketFactory(socketFactory: SocketFactory): Interceptor.Chain = this

            override fun withRetryOnConnectionFailure(retryOnConnectionFailure: Boolean): Interceptor.Chain = this

            override fun withAuthenticator(authenticator: Authenticator): Interceptor.Chain = this

            override fun withCookieJar(cookieJar: CookieJar): Interceptor.Chain = this

            override fun withCache(cache: Cache?): Interceptor.Chain = this

            override fun withProxy(proxy: Proxy?): Interceptor.Chain = this

            override fun withProxySelector(proxySelector: ProxySelector): Interceptor.Chain = this

            override fun withProxyAuthenticator(proxyAuthenticator: Authenticator): Interceptor.Chain = this

            override fun withSslSocketFactory(
                sslSocketFactory: SSLSocketFactory?,
                x509TrustManager: X509TrustManager?,
            ): Interceptor.Chain = this

            override fun withHostnameVerifier(hostnameVerifier: HostnameVerifier): Interceptor.Chain = this

            override fun withCertificatePinner(certificatePinner: CertificatePinner): Interceptor.Chain = this

            override fun withConnectionPool(connectionPool: ConnectionPool): Interceptor.Chain = this
        }
}
