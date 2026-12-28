package com.lithub.android

import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class InFlightImageCoalescerCallFactoryTest {
    @Test
    fun `ten concurrent async GET requests coalesce into one upstream call`() {
        val payload = ByteArray(SAMPLE_PAYLOAD_BYTES) { index -> (index % PAYLOAD_MODULO).toByte() }
        val upstreamCalls = AtomicInteger(0)
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val dispatcher = Dispatcher()
        val client =
            buildFakeClient(dispatcher) { req ->
                upstreamCalls.incrementAndGet()
                leaderEntered.countDown()
                assertTrue(releaseLeader.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                okImageResponse(req, payload)
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = LONG_TIMEOUT_MS)
        val url = "https://avatars.githubusercontent.com/u/1?s=160"

        try {
            val leaderFuture = enqueueForResult(factory, url)
            assertTrue(leaderEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            val followerFutures = (1 until CONCURRENT_REQUEST_COUNT).map { enqueueForResult(factory, url) }

            releaseLeader.countDown()
            val results = (listOf(leaderFuture) + followerFutures).map { it.get(TIMEOUT_SECONDS, TimeUnit.SECONDS) }

            assertEquals(1, upstreamCalls.get())
            results.forEach { (code, bytes) ->
                assertEquals(HTTP_OK, code)
                assertArrayEquals(payload, bytes)
            }
            assertEquals(0, factory.inFlightCount())
        } finally {
            releaseLeader.countDown()
            dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun `leader failure wakes followers for safe fallback and cleans up map`() {
        val fallbackBody = "fallback-image".toByteArray()
        val upstreamCalls = AtomicInteger(0)
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val dispatcher = Dispatcher()
        val client =
            buildFakeClient(dispatcher) { req ->
                if (upstreamCalls.incrementAndGet() == 1) {
                    leaderEntered.countDown()
                    assertTrue(releaseLeader.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                    throw IOException("Upstream failure")
                }
                okImageResponse(req, fallbackBody)
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = LONG_TIMEOUT_MS)
        val url = "https://avatars.githubusercontent.com/u/2?s=160"

        try {
            val leaderFuture = enqueueForResult(factory, url)
            assertTrue(leaderEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            val followerFuture = enqueueForResult(factory, url)

            releaseLeader.countDown()
            val leaderFailure = runCatching { leaderFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS) }
            assertTrue(leaderFailure.isFailure)
            assertTrue(leaderFailure.exceptionOrNull()?.cause is IOException)

            val (followerCode, followerBytes) = followerFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            assertEquals(HTTP_OK, followerCode)
            assertArrayEquals(fallbackBody, followerBytes)
            assertEquals(2, upstreamCalls.get())
            assertEquals(0, factory.inFlightCount())
        } finally {
            releaseLeader.countDown()
            dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun `non-200 leader response causes followers to fall back and cleans up map`() {
        val fallbackBody = "recovered-image".toByteArray()
        val upstreamCalls = AtomicInteger(0)
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val dispatcher = Dispatcher()
        val client =
            buildFakeClient(dispatcher) { req ->
                if (upstreamCalls.incrementAndGet() == 1) {
                    leaderEntered.countDown()
                    assertTrue(releaseLeader.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                    Response
                        .Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(HTTP_NOT_FOUND)
                        .message("Not Found")
                        .body("missing".toResponseBody("text/plain".toMediaType()))
                        .build()
                } else {
                    okImageResponse(req, fallbackBody)
                }
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = LONG_TIMEOUT_MS)
        val url = "https://avatars.githubusercontent.com/u/3?s=160"

        try {
            val leaderFuture = enqueueForResult(factory, url)
            assertTrue(leaderEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            val followerFuture = enqueueForResult(factory, url)

            releaseLeader.countDown()
            assertEquals(HTTP_NOT_FOUND, leaderFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).first)
            val (followerCode, followerBytes) = followerFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            assertEquals(HTTP_OK, followerCode)
            assertArrayEquals(fallbackBody, followerBytes)
            assertEquals(2, upstreamCalls.get())
            assertEquals(0, factory.inFlightCount())
        } finally {
            releaseLeader.countDown()
            dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun `payload larger than MAX_SHARED_IMAGE_BYTES falls back without sharing and cleans up map`() {
        val oversizedPayload = ByteArray(LitHubApplication.MAX_SHARED_IMAGE_BYTES + 1) { OVERSIZED_FILL_BYTE }
        val upstreamCalls = AtomicInteger(0)
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val dispatcher = Dispatcher()
        val client =
            buildFakeClient(dispatcher) { req ->
                if (upstreamCalls.incrementAndGet() == 1) {
                    leaderEntered.countDown()
                    assertTrue(releaseLeader.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                }
                okImageResponse(req, oversizedPayload)
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = LONG_TIMEOUT_MS)
        val url = "https://avatars.githubusercontent.com/u/4?s=160"

        try {
            val leaderFuture = enqueueForResult(factory, url)
            assertTrue(leaderEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            val followerFuture = enqueueForResult(factory, url)

            releaseLeader.countDown()
            assertEquals(oversizedPayload.size, leaderFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).second.size)
            assertEquals(oversizedPayload.size, followerFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).second.size)
            assertEquals(2, upstreamCalls.get())
            assertEquals(0, factory.inFlightCount())
        } finally {
            releaseLeader.countDown()
            dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun `authorized and non-GET requests bypass coalescing`() {
        val upstreamCalls = AtomicInteger(0)
        val dispatcher = Dispatcher()
        val client =
            buildFakeClient(dispatcher) { req ->
                upstreamCalls.incrementAndGet()
                okImageResponse(req, req.method.toByteArray())
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = LONG_TIMEOUT_MS)

        try {
            val authRequest =
                Request
                    .Builder()
                    .url("https://avatars.githubusercontent.com/u/7?s=160")
                    .header("Authorization", "Bearer secret")
                    .build()
            factory.newCall(authRequest).execute().close()

            val headRequest =
                Request
                    .Builder()
                    .url("https://avatars.githubusercontent.com/u/7?s=160")
                    .head()
                    .build()
            factory.newCall(headRequest).execute().close()

            assertEquals(2, upstreamCalls.get())
            assertEquals(0, factory.inFlightCount())
        } finally {
            dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun `synchronous execute coalesces concurrent calls and supports cancellation without fallback`() {
        val payload = "sync-shared".toByteArray()
        val upstreamCalls = AtomicInteger(0)
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val dispatcher = Dispatcher()
        val client =
            buildFakeClient(dispatcher) { req ->
                upstreamCalls.incrementAndGet()
                leaderEntered.countDown()
                assertTrue(releaseLeader.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                okImageResponse(req, payload)
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = LONG_TIMEOUT_MS)
        val executor = Executors.newFixedThreadPool(SYNC_POOL_SIZE)
        val url = "https://avatars.githubusercontent.com/u/9"

        try {
            val leaderFuture =
                executor.submit<ByteArray> {
                    factory.newCall(Request.Builder().url(url).build()).execute().use { it.body.bytes() }
                }
            assertTrue(leaderEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

            val followerFuture =
                executor.submit<ByteArray> {
                    factory.newCall(Request.Builder().url("$url?s=160").build()).execute().use { it.body.bytes() }
                }
            val canceledCall = factory.newCall(Request.Builder().url(url).build())
            val canceledFuture =
                executor.submit<Result<Response>> {
                    runCatching { canceledCall.execute() }
                }
            Thread.sleep(SHORT_SLEEP_MS)
            canceledCall.cancel()

            val canceledResult = canceledFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            assertTrue(canceledResult.isFailure)
            assertTrue(canceledResult.exceptionOrNull() is IOException)

            releaseLeader.countDown()
            assertArrayEquals(payload, leaderFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            assertArrayEquals(payload, followerFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            assertEquals(1, upstreamCalls.get())
            assertEquals(0, factory.inFlightCount())
        } finally {
            releaseLeader.countDown()
            executor.shutdownNow()
            dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun `interrupted synchronous follower restores interrupt status and falls back safely`() {
        val leaderBody = "leader-body".toByteArray()
        val fallbackBody = "interrupted-fallback".toByteArray()
        val upstreamCalls = AtomicInteger(0)
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val followerStarted = CountDownLatch(1)
        val followerThreadRef = AtomicReference<Thread>()
        val followerInterrupted = AtomicBoolean(false)
        val dispatcher = Dispatcher()
        val client =
            buildFakeClient(dispatcher) { req ->
                if (upstreamCalls.incrementAndGet() == 1) {
                    leaderEntered.countDown()
                    assertTrue(releaseLeader.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                    okImageResponse(req, leaderBody)
                } else {
                    okImageResponse(req, fallbackBody)
                }
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = LONG_TIMEOUT_MS)
        val executor = Executors.newFixedThreadPool(2)
        val url = "https://avatars.githubusercontent.com/u/5?s=160"

        try {
            val leaderFuture =
                executor.submit<Int> {
                    factory.newCall(Request.Builder().url(url).build()).execute().use { it.code }
                }
            assertTrue(leaderEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

            val followerFuture =
                executor.submit<Pair<Int, ByteArray>> {
                    followerThreadRef.set(Thread.currentThread())
                    followerStarted.countDown()
                    try {
                        factory.newCall(Request.Builder().url(url).build()).execute().use { res ->
                            followerInterrupted.set(Thread.currentThread().isInterrupted)
                            res.code to res.body.bytes()
                        }
                    } finally {
                        Thread.interrupted()
                    }
                }
            assertTrue(followerStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            Thread.sleep(SHORT_SLEEP_MS)
            followerThreadRef.get().interrupt()

            val (followerCode, followerBytes) = followerFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            assertEquals(HTTP_OK, followerCode)
            assertArrayEquals(fallbackBody, followerBytes)
            assertTrue("Expected interrupt flag to be restored", followerInterrupted.get())

            releaseLeader.countDown()
            assertEquals(HTTP_OK, leaderFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            assertEquals(2, upstreamCalls.get())
            assertEquals(0, factory.inFlightCount())
        } finally {
            releaseLeader.countDown()
            executor.shutdownNow()
            dispatcher.executorService.shutdownNow()
        }
    }

    private fun buildFakeClient(
        dispatcher: Dispatcher,
        handler: (Request) -> Response,
    ): OkHttpClient =
        OkHttpClient
            .Builder()
            .dispatcher(dispatcher)
            .addInterceptor { chain -> handler(chain.request()) }
            .build()

    private fun enqueueForResult(
        factory: Call.Factory,
        url: String,
    ): CompletableFuture<Pair<Int, ByteArray>> {
        val future = CompletableFuture<Pair<Int, ByteArray>>()
        factory.newCall(Request.Builder().url(url).build()).enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException,
                ) {
                    future.completeExceptionally(e)
                }

                override fun onResponse(
                    call: Call,
                    response: Response,
                ) {
                    response.use { res ->
                        future.complete(res.code to res.body.bytes())
                    }
                }
            },
        )
        return future
    }

    private fun okImageResponse(
        request: Request,
        bytes: ByteArray,
    ): Response =
        Response
            .Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(HTTP_OK)
            .message("OK")
            .header("Content-Type", "image/png")
            .body(bytes.toResponseBody("image/png".toMediaType()))
            .build()

    private companion object {
        private const val HTTP_OK = 200
        private const val HTTP_NOT_FOUND = 404
        private const val SAMPLE_PAYLOAD_BYTES = 1024
        private const val PAYLOAD_MODULO = 251
        private const val OVERSIZED_FILL_BYTE: Byte = 0x2A
        private const val CONCURRENT_REQUEST_COUNT = 10
        private const val SYNC_POOL_SIZE = 3
        private const val TIMEOUT_SECONDS = 5L
        private const val LONG_TIMEOUT_MS = 5_000L
        private const val SHORT_SLEEP_MS = 50L
    }
}
