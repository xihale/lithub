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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class InFlightImageCoalescerDispatcherTest {
    @Test
    fun `blocked leader and ten duplicate followers do not block seven distinct URLs on real dispatcher`() {
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val leaderUpstreamCalls = AtomicInteger(0)
        val distinctUpstreamCalls = AtomicInteger(0)
        val leaderPayload = "leader-avatar".toByteArray()
        val dispatcher =
            Dispatcher().apply {
                maxRequests = MAX_REQUESTS
                maxRequestsPerHost = MAX_REQUESTS_PER_HOST
            }
        val client =
            buildFakeClient(dispatcher) { req ->
                if (req.url.encodedPath == "/u/100") {
                    leaderUpstreamCalls.incrementAndGet()
                    leaderEntered.countDown()
                    assertTrue(releaseLeader.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                    okImageResponse(req, leaderPayload)
                } else {
                    distinctUpstreamCalls.incrementAndGet()
                    okImageResponse(req, req.url.encodedPath.toByteArray())
                }
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = LONG_TIMEOUT_MS)

        try {
            val leaderResult = enqueueForResult(factory, "https://avatars.githubusercontent.com/u/100")
            assertTrue("Leader did not enter dispatcher", leaderEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

            val followerResults =
                (0 until DUPLICATE_FOLLOWER_COUNT).map { index ->
                    val url =
                        if (index % 2 == 0) {
                            "https://avatars.githubusercontent.com/u/100"
                        } else {
                            "https://avatars.githubusercontent.com/u/100?s=160"
                        }
                    enqueueForResult(factory, url)
                }

            assertEquals("Waiting followers must hold 0 extra dispatcher slots", 1, dispatcher.runningCallsCount())
            assertEquals("Waiting followers must not queue in dispatcher", 0, dispatcher.queuedCallsCount())

            val distinctUrls =
                (1..DISTINCT_URL_COUNT).map {
                    "https://avatars.githubusercontent.com/u/${100 + it}?s=160"
                }
            assertDistinctUrlsCompleteWhileLeaderBlocked(factory, distinctUrls, releaseLeader)
            assertEquals(DISTINCT_URL_COUNT, distinctUpstreamCalls.get())

            releaseLeader.countDown()
            (listOf(leaderResult) + followerResults).forEach { future ->
                val (code, bytes) = future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                assertEquals(HTTP_OK, code)
                assertArrayEquals(leaderPayload, bytes)
            }
            assertEquals(1, leaderUpstreamCalls.get())
            assertEquals(0, factory.inFlightCount())
        } finally {
            releaseLeader.countDown()
            dispatcher.executorService.shutdownNow()
        }
    }

    private fun assertDistinctUrlsCompleteWhileLeaderBlocked(
        factory: Call.Factory,
        distinctUrls: List<String>,
        releaseLeader: CountDownLatch,
    ) {
        val distinctResults = distinctUrls.map { url -> enqueueForResult(factory, url) }
        distinctUrls.zip(distinctResults).forEach { (url, future) ->
            val (code, bytes) = future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            assertEquals(HTTP_OK, code)
            assertArrayEquals(url.substringAfter(".com").substringBefore("?").toByteArray(), bytes)
        }
        assertEquals("Leader should still be blocked while distinct URLs finished", 1L, releaseLeader.count)
    }

    @Test
    fun `normalized avatar URLs without size query coalesce with explicit s=160 URL`() {
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val upstreamCalls = AtomicInteger(0)
        val seenUrls = mutableListOf<String>()
        val payload = "normalized-avatar".toByteArray()
        val dispatcher = Dispatcher()
        val client =
            buildFakeClient(dispatcher) { req ->
                upstreamCalls.incrementAndGet()
                synchronized(seenUrls) { seenUrls.add(req.url.toString()) }
                leaderEntered.countDown()
                assertTrue(releaseLeader.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                okImageResponse(req, payload)
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = LONG_TIMEOUT_MS)

        try {
            val rawCallFuture = enqueueForResult(factory, "https://avatars.githubusercontent.com/u/1")
            assertTrue(leaderEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            val sizedCallFuture = enqueueForResult(factory, "https://avatars.githubusercontent.com/u/1?s=160")

            releaseLeader.countDown()
            val (rawCode, rawBytes) = rawCallFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            val (sizedCode, sizedBytes) = sizedCallFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)

            assertEquals(HTTP_OK, rawCode)
            assertEquals(HTTP_OK, sizedCode)
            assertArrayEquals(payload, rawBytes)
            assertArrayEquals(payload, sizedBytes)
            assertEquals(1, upstreamCalls.get())
            assertEquals(listOf("https://avatars.githubusercontent.com/u/1?s=160"), seenUrls)
            assertEquals(0, factory.inFlightCount())
        } finally {
            releaseLeader.countDown()
            dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun `canceled follower before and during wait delivers Canceled once without fallback or canceling leader`() {
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val upstreamCalls = AtomicInteger(0)
        val leaderPayload = "leader-still-ok".toByteArray()
        val dispatcher = Dispatcher()
        val client =
            buildFakeClient(dispatcher) { req ->
                upstreamCalls.incrementAndGet()
                leaderEntered.countDown()
                assertTrue(releaseLeader.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                okImageResponse(req, leaderPayload)
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = LONG_TIMEOUT_MS)
        val url = "https://avatars.githubusercontent.com/u/6?s=160"

        try {
            val leaderFuture = enqueueForResult(factory, url)
            assertTrue(leaderEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

            val preCanceledCall = factory.newCall(Request.Builder().url(url).build())
            preCanceledCall.cancel()
            val preCanceledCount = AtomicInteger(0)
            val preCanceledFailure = CompletableFuture<IOException>()
            preCanceledCall.enqueue(failureOnlyCallback(preCanceledCount, preCanceledFailure))

            val waitingFollowerCall = factory.newCall(Request.Builder().url(url).build())
            val waitingCount = AtomicInteger(0)
            val waitingFailure = CompletableFuture<IOException>()
            waitingFollowerCall.enqueue(failureOnlyCallback(waitingCount, waitingFailure))
            waitingFollowerCall.cancel()

            assertEquals("Canceled", preCanceledFailure.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).message)
            assertEquals("Canceled", waitingFailure.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).message)
            assertEquals(1, preCanceledCount.get())
            assertEquals(1, waitingCount.get())

            releaseLeader.countDown()
            val (leaderCode, leaderBytes) = leaderFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            assertEquals(HTTP_OK, leaderCode)
            assertArrayEquals(leaderPayload, leaderBytes)
            assertEquals("Canceled followers must not issue fallback calls", 1, upstreamCalls.get())
            assertEquals(1, preCanceledCount.get())
            assertEquals(1, waitingCount.get())
            assertEquals(0, factory.inFlightCount())
        } finally {
            releaseLeader.countDown()
            dispatcher.executorService.shutdownNow()
        }
    }

    @Test
    fun `follower timeout falls back to independent upstream request and cleans up map`() {
        val leaderEntered = CountDownLatch(1)
        val releaseLeader = CountDownLatch(1)
        val upstreamCalls = AtomicInteger(0)
        val leaderPayload = "slow-leader".toByteArray()
        val fallbackPayload = "timeout-fallback".toByteArray()
        val dispatcher = Dispatcher()
        val client =
            buildFakeClient(dispatcher) { req ->
                if (upstreamCalls.incrementAndGet() == 1) {
                    leaderEntered.countDown()
                    assertTrue(releaseLeader.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                    okImageResponse(req, leaderPayload)
                } else {
                    okImageResponse(req, fallbackPayload)
                }
            }
        val factory = InFlightImageCoalescerCallFactory(delegate = client, followerTimeoutMs = SHORT_TIMEOUT_MS)
        val url = "https://avatars.githubusercontent.com/u/8?s=160"

        try {
            val leaderFuture = enqueueForResult(factory, url)
            assertTrue(leaderEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

            val followerFuture = enqueueForResult(factory, url)
            val (followerCode, followerBytes) = followerFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            assertEquals(HTTP_OK, followerCode)
            assertArrayEquals(fallbackPayload, followerBytes)
            assertFalse("Leader should still be blocked when timeout fallback succeeds", leaderFuture.isDone)

            releaseLeader.countDown()
            val (leaderCode, leaderBytes) = leaderFuture.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            assertEquals(HTTP_OK, leaderCode)
            assertArrayEquals(leaderPayload, leaderBytes)
            assertEquals(2, upstreamCalls.get())
            assertEquals(0, factory.inFlightCount())
        } finally {
            releaseLeader.countDown()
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

    private fun failureOnlyCallback(
        invocations: AtomicInteger,
        failureFuture: CompletableFuture<IOException>,
    ): Callback =
        object : Callback {
            override fun onFailure(
                call: Call,
                e: IOException,
            ) {
                invocations.incrementAndGet()
                failureFuture.complete(e)
            }

            override fun onResponse(
                call: Call,
                response: Response,
            ) {
                invocations.incrementAndGet()
                response.close()
                failureFuture.completeExceptionally(AssertionError("Unexpected onResponse"))
            }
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
        private const val MAX_REQUESTS = 32
        private const val MAX_REQUESTS_PER_HOST = 8
        private const val DUPLICATE_FOLLOWER_COUNT = 10
        private const val DISTINCT_URL_COUNT = 7
        private const val TIMEOUT_SECONDS = 5L
        private const val LONG_TIMEOUT_MS = 5_000L
        private const val SHORT_TIMEOUT_MS = 150L
    }
}
