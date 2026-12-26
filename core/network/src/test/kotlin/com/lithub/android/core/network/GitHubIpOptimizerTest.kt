package com.lithub.android.core.network

import com.lithub.android.core.model.DnsHostSnapshot
import com.lithub.android.core.model.DnsNodeGroup
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class GitHubIpOptimizerTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun createDns(): DohGitHubDns =
        DohGitHubDns(
            configProvider = NetworkAccelerationConfigProvider.Default,
            json = json,
            dohFetcher = { null },
        )

    private fun sampleSnapshot(
        dnsOnlyMode: Boolean,
        timestampMs: Long = 1_000L,
    ): DnsOptimizationSnapshot =
        DnsOptimizationSnapshot(
            lastRefreshedAtMs = timestampMs,
            isRefreshing = false,
            dnsOnlyMode = dnsOnlyMode,
            fastlyBestIp = "185.199.108.133",
            fastlyBestRttMs = if (dnsOnlyMode) null else 42L,
            coreBestIp = "20.205.243.168",
            coreBestRttMs = if (dnsOnlyMode) null else 65L,
            hosts =
                listOf(
                    DnsHostSnapshot(
                        host = "api.github.com",
                        group = DnsNodeGroup.GITHUB_CORE,
                        ips = listOf("20.205.243.168"),
                        bestIp = "20.205.243.168",
                        bestRttMs = if (dnsOnlyMode) null else 65L,
                    ),
                ),
        )

    @Test
    fun `concurrent same-mode refreshAndOptimize calls coalesce onto a single probe wave`() =
        runBlocking {
            val dns = createDns()
            val probeCalls = AtomicInteger(0)
            val probeEntered = CompletableDeferred<Unit>()
            val releaseProbe = CompletableDeferred<Unit>()

            val optimizer =
                GitHubIpOptimizer.createForTest(
                    dohGitHubDns = dns,
                    json = json,
                ) { dnsOnlyMode ->
                    probeCalls.incrementAndGet()
                    probeEntered.complete(Unit)
                    releaseProbe.await()
                    sampleSnapshot(dnsOnlyMode = dnsOnlyMode, timestampMs = 10_000L)
                }

            val first = async(Dispatchers.Default) { optimizer.refreshAndOptimize(dnsOnlyMode = false) }
            withTimeout(2_000L) { probeEntered.await() }
            assertTrue(dns.snapshotFlow.value.isRefreshing)

            val second = async(Dispatchers.Default) { optimizer.refreshAndOptimize(dnsOnlyMode = false) }
            delay(30L)
            releaseProbe.complete(Unit)

            val (firstSnap, secondSnap) = withTimeout(2_000L) { listOf(first, second).awaitAll() }
            assertEquals(1, probeCalls.get())
            assertEquals(firstSnap, secondSnap)
            assertFalse(dns.snapshotFlow.value.isRefreshing)
            assertEquals("20.205.243.168", dns.snapshotFlow.value.coreBestIp)
        }

    @Test
    fun `mode change cancels superseded run and completes with requested dnsOnlyMode`() =
        runBlocking {
            val dns = createDns()
            val fullProbeEntered = CompletableDeferred<Unit>()
            val fullProbeCancelled = CompletableDeferred<Unit>()
            val dnsOnlyEntered = CompletableDeferred<Unit>()
            val releaseDnsOnly = CompletableDeferred<Unit>()
            val observedModes = mutableListOf<Boolean>()

            val optimizer =
                GitHubIpOptimizer.createForTest(
                    dohGitHubDns = dns,
                    json = json,
                ) { dnsOnlyMode ->
                    synchronized(observedModes) { observedModes.add(dnsOnlyMode) }
                    if (!dnsOnlyMode) {
                        fullProbeEntered.complete(Unit)
                        try {
                            CompletableDeferred<Unit>().await()
                        } catch (cancelled: CancellationException) {
                            fullProbeCancelled.complete(Unit)
                            throw cancelled
                        }
                        sampleSnapshot(dnsOnlyMode = false, timestampMs = 1_000L)
                    } else {
                        dnsOnlyEntered.complete(Unit)
                        releaseDnsOnly.await()
                        sampleSnapshot(dnsOnlyMode = true, timestampMs = 2_000L)
                    }
                }

            val firstCaller =
                async(Dispatchers.Default) {
                    runCatching { optimizer.refreshAndOptimize(dnsOnlyMode = false) }
                }
            withTimeout(2_000L) { fullProbeEntered.await() }
            assertTrue(dns.snapshotFlow.value.isRefreshing)

            val secondCaller =
                async(Dispatchers.Default) {
                    optimizer.refreshAndOptimize(dnsOnlyMode = true)
                }
            withTimeout(2_000L) {
                fullProbeCancelled.await()
                dnsOnlyEntered.await()
            }
            // Old run's finally block must not reset isRefreshing while the newer run is active.
            assertTrue(dns.snapshotFlow.value.isRefreshing)

            releaseDnsOnly.complete(Unit)
            val secondSnapshot = withTimeout(2_000L) { secondCaller.await() }
            val firstResult = withTimeout(2_000L) { firstCaller.await() }

            assertTrue(firstResult.exceptionOrNull() is CancellationException)
            assertTrue(secondSnapshot.dnsOnlyMode)
            assertFalse(dns.snapshotFlow.value.isRefreshing)
            assertTrue(dns.snapshotFlow.value.dnsOnlyMode)
            assertEquals(listOf(false, true), observedModes)
        }

    @Test
    fun `cancelling caller coroutine resets isRefreshing once shared run finishes`() =
        runBlocking {
            val dns = createDns()
            val probeEntered = CompletableDeferred<Unit>()
            val releaseProbe = CompletableDeferred<Unit>()

            val optimizer =
                GitHubIpOptimizer.createForTest(
                    dohGitHubDns = dns,
                    json = json,
                ) { dnsOnlyMode ->
                    probeEntered.complete(Unit)
                    releaseProbe.await()
                    sampleSnapshot(dnsOnlyMode = dnsOnlyMode, timestampMs = 3_000L)
                }

            val callerJob =
                launch(Dispatchers.Default) {
                    optimizer.refreshAndOptimize(dnsOnlyMode = false)
                }
            withTimeout(2_000L) { probeEntered.await() }
            assertTrue(dns.snapshotFlow.value.isRefreshing)

            callerJob.cancelAndJoin()
            releaseProbe.complete(Unit)

            withTimeout(2_000L) {
                while (dns.snapshotFlow.value.isRefreshing) {
                    delay(10L)
                }
            }
            assertFalse(dns.snapshotFlow.value.isRefreshing)
        }

    @Test
    fun `throwing during probing resets isRefreshing and allows subsequent refresh`() =
        runBlocking {
            val dns = createDns()
            val attempt = AtomicInteger(0)

            val optimizer =
                GitHubIpOptimizer.createForTest(
                    dohGitHubDns = dns,
                    json = json,
                ) { dnsOnlyMode ->
                    if (attempt.incrementAndGet() == 1) {
                        throw IOException("simulated probe failure")
                    }
                    sampleSnapshot(dnsOnlyMode = dnsOnlyMode, timestampMs = 4_000L)
                }

            val failure = runCatching { optimizer.refreshAndOptimize(dnsOnlyMode = false) }
            assertTrue(failure.exceptionOrNull() is IOException)
            assertFalse(dns.snapshotFlow.value.isRefreshing)

            val recovered = optimizer.refreshAndOptimize(dnsOnlyMode = false)
            assertEquals(4_000L, recovered.lastRefreshedAtMs)
            assertFalse(dns.snapshotFlow.value.isRefreshing)
        }

    @Test
    fun `benchmark compares serialized mutex baseline against coalesced single-flight probes`() =
        runBlocking {
            val callers = 3
            val waveDelayMs = 120L

            // Baseline: serialized Mutex.withLock holding the lock across the probe wave.
            val baselineMutex = Mutex()
            val baselineExecutions = AtomicInteger(0)
            val baselineStartNanos = System.nanoTime()
            (1..callers)
                .map {
                    async(Dispatchers.Default) {
                        baselineMutex.withLock {
                            baselineExecutions.incrementAndGet()
                            delay(waveDelayMs)
                            sampleSnapshot(dnsOnlyMode = false)
                        }
                    }
                }.awaitAll()
            val baselineElapsedMs = (System.nanoTime() - baselineStartNanos) / 1_000_000L

            // Post-fix: coalesced single-flight refreshAndOptimize.
            val dns = createDns()
            val coalescedExecutions = AtomicInteger(0)
            val optimizer =
                GitHubIpOptimizer.createForTest(
                    dohGitHubDns = dns,
                    json = json,
                ) { dnsOnlyMode ->
                    coalescedExecutions.incrementAndGet()
                    delay(waveDelayMs)
                    sampleSnapshot(dnsOnlyMode = dnsOnlyMode)
                }
            val coalescedStartNanos = System.nanoTime()
            val results =
                (1..callers)
                    .map {
                        async(Dispatchers.Default) {
                            optimizer.refreshAndOptimize(dnsOnlyMode = false)
                        }
                    }.awaitAll()
            val coalescedElapsedMs = (System.nanoTime() - coalescedStartNanos) / 1_000_000L

            println(
                "GitHubIpOptimizer benchmark (N=$callers, wave=${waveDelayMs}ms): " +
                    "baseline=${baselineElapsedMs}ms (${baselineExecutions.get()} runs) vs " +
                    "coalesced=${coalescedElapsedMs}ms (${coalescedExecutions.get()} run)",
            )

            assertEquals(callers, baselineExecutions.get())
            assertEquals(1, coalescedExecutions.get())
            assertEquals(1, results.distinct().size)
            assertTrue(
                "Expected coalesced (${coalescedElapsedMs}ms) to be significantly faster than " +
                    "baseline (${baselineElapsedMs}ms)",
                coalescedElapsedMs < baselineElapsedMs * 2 / 3,
            )
            assertFalse(dns.snapshotFlow.value.isRefreshing)
        }
}
