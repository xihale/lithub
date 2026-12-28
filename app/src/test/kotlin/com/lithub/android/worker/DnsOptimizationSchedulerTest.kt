package com.lithub.android.worker

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.lithub.android.core.model.DnsOptimizationSnapshot
import kotlinx.coroutines.asCoroutineDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DnsOptimizationSchedulerTest {
    private lateinit var context: Context
    private lateinit var workManager: WorkManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (!WorkManager.isInitialized()) {
            val config =
                Configuration
                    .Builder()
                    .setMinimumLoggingLevel(Log.DEBUG)
                    .build()
            WorkManager.initialize(context, config)
        }
        workManager = WorkManager.getInstance(context)
        workManager.cancelAllWork().result.get(5, TimeUnit.SECONDS)
        workManager.pruneWork().result.get(5, TimeUnit.SECONDS)
    }

    @After
    fun tearDown() {
        workManager.cancelAllWork().result.get(5, TimeUnit.SECONDS)
        workManager.pruneWork().result.get(5, TimeUnit.SECONDS)
    }

    @Test
    fun `scheduler dispatches WorkManager calls off caller thread without blocking`() {
        val executor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "dns-io-test") }
        try {
            val callerThreadName = Thread.currentThread().name
            val observedThreads = Collections.synchronizedList(mutableListOf<String>())
            val startedLatch = CountDownLatch(1)
            val releaseLatch = CountDownLatch(1)
            val completedLatch = CountDownLatch(2)

            val scheduler =
                DnsOptimizationScheduler(
                    context = context,
                    dispatcher = executor.asCoroutineDispatcher(),
                    workManagerProvider = { ctx ->
                        observedThreads.add(Thread.currentThread().name)
                        if (startedLatch.count > 0) {
                            startedLatch.countDown()
                            assertTrue(releaseLatch.await(5, TimeUnit.SECONDS))
                        }
                        completedLatch.countDown()
                        WorkManager.getInstance(ctx)
                    },
                )

            val startNs = System.nanoTime()
            scheduler.schedulePeriodicRefresh(intervalMinutes = 120, replaceExisting = true)
            scheduler.cancelPeriodicRefresh()
            val callerElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)

            assertTrue("WorkManager provider must run asynchronously", startedLatch.await(5, TimeUnit.SECONDS))
            assertTrue(
                "Caller thread must return immediately without waiting on WorkManager (was ${callerElapsedMs}ms)",
                callerElapsedMs < 500L,
            )

            releaseLatch.countDown()
            assertTrue(completedLatch.await(5, TimeUnit.SECONDS))

            assertEquals(2, observedThreads.size)
            observedThreads.forEach { threadName ->
                assertNotEquals(callerThreadName, threadName)
                assertTrue(
                    "Expected dns-io-test thread, got $threadName",
                    threadName.startsWith("dns-io-test"),
                )
            }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `rapid toggles execute in strict FIFO order`() {
        val executor = Executors.newFixedThreadPool(4)
        try {
            val invocationOrder = Collections.synchronizedList(mutableListOf<Int>())
            val sequenceCounter = AtomicInteger(0)
            val firstSequenceDone = CountDownLatch(4)

            val scheduler =
                DnsOptimizationScheduler(
                    context = context,
                    dispatcher = executor.asCoroutineDispatcher(),
                    workManagerProvider = { ctx ->
                        val step = sequenceCounter.incrementAndGet()
                        if (step == 1) {
                            Thread.sleep(40L)
                        }
                        invocationOrder.add(step)
                        firstSequenceDone.countDown()
                        WorkManager.getInstance(ctx)
                    },
                )

            // Enable -> disable -> update -> disable: final state must be CANCELLED
            scheduler.schedulePeriodicRefresh(intervalMinutes = 60, replaceExisting = false)
            scheduler.cancelPeriodicRefresh()
            scheduler.schedulePeriodicRefresh(intervalMinutes = 180, replaceExisting = true)
            scheduler.cancelPeriodicRefresh()

            assertTrue(firstSequenceDone.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(1, 2, 3, 4), invocationOrder)

            waitUntil {
                val infos =
                    workManager
                        .getWorkInfosForUniqueWork(DnsOptimizationScheduler.UNIQUE_PERIODIC_WORK_NAME)
                        .get(5, TimeUnit.SECONDS)
                infos.isNotEmpty() && infos.all { it.state == WorkInfo.State.CANCELLED }
            }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `schedulePeriodicRefresh preserves request configuration and clamps interval`() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val done = CountDownLatch(1)
            val scheduler =
                DnsOptimizationScheduler(
                    context = context,
                    dispatcher = executor.asCoroutineDispatcher(),
                    workManagerProvider = { ctx ->
                        val wm = WorkManager.getInstance(ctx)
                        done.countDown()
                        wm
                    },
                )
            scheduler.schedulePeriodicRefresh(intervalMinutes = 5, replaceExisting = true)
            assertTrue(done.await(5, TimeUnit.SECONDS))

            waitUntil {
                val infos =
                    workManager
                        .getWorkInfosForUniqueWork(DnsOptimizationScheduler.UNIQUE_PERIODIC_WORK_NAME)
                        .get(5, TimeUnit.SECONDS)
                infos.any { it.state == WorkInfo.State.ENQUEUED }
            }

            val periodicInfo =
                workManager
                    .getWorkInfosForUniqueWork(DnsOptimizationScheduler.UNIQUE_PERIODIC_WORK_NAME)
                    .get(5, TimeUnit.SECONDS)
                    .first { it.state == WorkInfo.State.ENQUEUED }
            assertTrue(DnsOptimizationScheduler.WORK_TAG in periodicInfo.tags)
            assertEquals(NetworkType.CONNECTED, periodicInfo.constraints.requiredNetworkType)
            assertTrue(periodicInfo.constraints.requiresBatteryNotLow())
            assertEquals(
                TimeUnit.MINUTES.toMillis(DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES.toLong()),
                periodicInfo.periodicityInfo?.repeatIntervalMillis,
            )
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `non-cancellation WorkManager failure is caught and does not break subsequent calls`() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val calls = AtomicInteger(0)
            val secondCallDone = CountDownLatch(1)
            val scheduler =
                DnsOptimizationScheduler(
                    context = context,
                    dispatcher = executor.asCoroutineDispatcher(),
                    workManagerProvider = { ctx ->
                        if (calls.incrementAndGet() == 1) {
                            error("Simulated WorkManager init failure")
                        }
                        val wm = WorkManager.getInstance(ctx)
                        secondCallDone.countDown()
                        wm
                    },
                )

            scheduler.schedulePeriodicRefresh(intervalMinutes = 60, replaceExisting = true)
            scheduler.cancelPeriodicRefresh()

            assertTrue(secondCallDone.await(5, TimeUnit.SECONDS))
            assertEquals(2, calls.get())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `offloaded caller-thread handoff avoids synchronous WorkManager latency`() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val simulatedInitDelayMs = 100L
            val completed = CountDownLatch(1)
            val scheduler =
                DnsOptimizationScheduler(
                    context = context,
                    dispatcher = executor.asCoroutineDispatcher(),
                    workManagerProvider = { ctx ->
                        Thread.sleep(simulatedInitDelayMs)
                        val wm = WorkManager.getInstance(ctx)
                        completed.countDown()
                        wm
                    },
                )

            val syncStartNs = System.nanoTime()
            Thread.sleep(simulatedInitDelayMs)
            WorkManager.getInstance(context)
            val syncDurationUs = TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - syncStartNs)

            val asyncStartNs = System.nanoTime()
            scheduler.schedulePeriodicRefresh(intervalMinutes = 60, replaceExisting = true)
            val asyncDurationUs = TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - asyncStartNs)

            assertTrue(completed.await(5, TimeUnit.SECONDS))
            println("DnsOptimizationScheduler latency: sync=${syncDurationUs}us, offloaded=${asyncDurationUs}us")
            assertTrue(
                "Expected offloaded handoff (${asyncDurationUs}us) to beat synchronous (${syncDurationUs}us)",
                asyncDurationUs < syncDurationUs / 2,
            )
        } finally {
            executor.shutdownNow()
        }
    }

    private fun waitUntil(
        timeoutMs: Long = 5_000L,
        condition: () -> Boolean,
    ) {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (System.nanoTime() < deadline) {
            if (condition()) return
            Thread.sleep(20L)
        }
        assertTrue("Condition was not satisfied within ${timeoutMs}ms", condition())
    }
}
