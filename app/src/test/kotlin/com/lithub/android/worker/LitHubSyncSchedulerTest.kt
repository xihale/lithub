package com.lithub.android.worker

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.asCoroutineDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class LitHubSyncSchedulerTest {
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
                    // Never execute workers: these tests assert on ENQUEUED WorkInfo records,
                    // and WorkManager may start them concurrently on a background executor,
                    // transiently moving work to RUNNING and racing the record queries.
                    .setExecutor { _ -> }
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
        val executor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "sync-io-test") }
        try {
            val callerThreadName = Thread.currentThread().name
            val observedThreads = Collections.synchronizedList(mutableListOf<String>())
            val startedLatch = CountDownLatch(1)
            val releaseLatch = CountDownLatch(1)
            val completedLatch = CountDownLatch(3)

            val scheduler =
                LitHubSyncScheduler(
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
            scheduler.schedulePeriodicSync(intervalMinutes = 30, replaceExisting = true)
            scheduler.cancelPeriodicSync()
            scheduler.triggerImmediateSync()
            val callerElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)

            assertTrue("WorkManager provider must run asynchronously", startedLatch.await(5, TimeUnit.SECONDS))
            assertTrue(
                "Caller thread must return immediately without waiting on WorkManager (was ${callerElapsedMs}ms)",
                callerElapsedMs < 500L,
            )

            releaseLatch.countDown()
            assertTrue(completedLatch.await(5, TimeUnit.SECONDS))

            assertEquals(3, observedThreads.size)
            observedThreads.forEach { threadName ->
                assertNotEquals(callerThreadName, threadName)
                assertTrue(
                    "Expected sync-io-test thread, got $threadName",
                    threadName.startsWith("sync-io-test"),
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
                LitHubSyncScheduler(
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
            scheduler.schedulePeriodicSync(intervalMinutes = 30, replaceExisting = false)
            scheduler.cancelPeriodicSync()
            scheduler.schedulePeriodicSync(intervalMinutes = 60, replaceExisting = true)
            scheduler.cancelPeriodicSync()

            assertTrue(firstSequenceDone.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(1, 2, 3, 4), invocationOrder)

            waitUntil {
                val infos =
                    workManager
                        .getWorkInfosForUniqueWork(LitHubSyncScheduler.UNIQUE_PERIODIC_SYNC_WORK_NAME)
                        .get(5, TimeUnit.SECONDS)
                infos.isNotEmpty() && infos.all { it.state == WorkInfo.State.CANCELLED }
            }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `schedulePeriodicSync and triggerImmediateSync preserve request configuration`() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val done = CountDownLatch(2)
            val scheduler =
                LitHubSyncScheduler(
                    context = context,
                    dispatcher = executor.asCoroutineDispatcher(),
                    workManagerProvider = { ctx ->
                        val wm = WorkManager.getInstance(ctx)
                        done.countDown()
                        wm
                    },
                )

            scheduler.schedulePeriodicSync(intervalMinutes = 10, replaceExisting = true)
            scheduler.triggerImmediateSync()
            assertTrue(done.await(5, TimeUnit.SECONDS))

            waitUntil {
                val periodic =
                    workManager
                        .getWorkInfosForUniqueWork(LitHubSyncScheduler.UNIQUE_PERIODIC_SYNC_WORK_NAME)
                        .get(5, TimeUnit.SECONDS)
                val immediate =
                    workManager
                        .getWorkInfosForUniqueWork(LitHubSyncScheduler.UNIQUE_IMMEDIATE_SYNC_WORK_NAME)
                        .get(5, TimeUnit.SECONDS)
                periodic.any { it.state == WorkInfo.State.ENQUEUED } &&
                    immediate.any { it.state == WorkInfo.State.ENQUEUED }
            }

            val periodicInfo =
                workManager
                    .getWorkInfosForUniqueWork(LitHubSyncScheduler.UNIQUE_PERIODIC_SYNC_WORK_NAME)
                    .get(5, TimeUnit.SECONDS)
                    .first { it.state == WorkInfo.State.ENQUEUED }
            assertTrue(LitHubSyncScheduler.SYNC_WORK_TAG in periodicInfo.tags)
            assertEquals(NetworkType.CONNECTED, periodicInfo.constraints.requiredNetworkType)
            assertTrue(periodicInfo.constraints.requiresBatteryNotLow())
            assertEquals(
                TimeUnit.MINUTES.toMillis(LitHubSyncScheduler.MIN_INTERVAL_MINUTES),
                periodicInfo.periodicityInfo?.repeatIntervalMillis,
            )

            val immediateInfo =
                workManager
                    .getWorkInfosForUniqueWork(LitHubSyncScheduler.UNIQUE_IMMEDIATE_SYNC_WORK_NAME)
                    .get(5, TimeUnit.SECONDS)
                    .first { it.state == WorkInfo.State.ENQUEUED }
            assertTrue(LitHubSyncScheduler.SYNC_WORK_TAG in immediateInfo.tags)
            assertEquals(NetworkType.CONNECTED, immediateInfo.constraints.requiredNetworkType)
            assertFalse(immediateInfo.constraints.requiresBatteryNotLow())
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
                LitHubSyncScheduler(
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

            scheduler.schedulePeriodicSync(intervalMinutes = 30, replaceExisting = true)
            scheduler.triggerImmediateSync()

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
                LitHubSyncScheduler(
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
            scheduler.triggerImmediateSync()
            val asyncDurationUs = TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - asyncStartNs)

            assertTrue(completed.await(5, TimeUnit.SECONDS))
            println("LitHubSyncScheduler latency: sync=${syncDurationUs}us, offloaded=${asyncDurationUs}us")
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
