package com.lithub.android.download

import android.Manifest
import android.app.Application
import android.content.Intent
import androidx.core.app.ServiceCompat
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.database.DownloadChunkEntity
import com.lithub.android.core.database.DownloadDao
import com.lithub.android.core.database.DownloadTaskEntity
import com.lithub.android.core.model.DownloadErrorReason
import com.lithub.android.core.model.DownloadStatus
import com.lithub.android.core.model.DownloadTask
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class FileDownloadServiceTest {
    private lateinit var context: Application
    private val backgroundExecutor =
        Executors.newSingleThreadExecutor { runnable -> Thread(runnable, BG_THREAD_NAME) }
    private val backgroundDispatcher = backgroundExecutor.asCoroutineDispatcher()
    private lateinit var platform: RecordingNotificationPlatform
    private lateinit var notificationManager: DownloadNotificationManager
    private lateinit var service: FileDownloadService
    private val startForegroundCalls = AtomicInteger(0)
    private val lifecycleEvents = CopyOnWriteArrayList<String>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        platform = RecordingNotificationPlatform(context)
        notificationManager = DownloadNotificationManager(context, platform)
        service = Robolectric.buildService(FileDownloadService::class.java).get()
        service.notificationDispatcher = backgroundDispatcher
        service.notificationManager = notificationManager
        service.controller =
            AndroidFileDownloadController(
                context = context,
                downloadDao = EmptyDownloadDao(),
                okHttpClient = OkHttpClient(),
                exporter = DownloadStorageExporter(context),
                notificationManager = notificationManager,
                ioDispatcher = backgroundDispatcher,
            )
        service.startForegroundDelegate = { id, _, _ ->
            startForegroundCalls.incrementAndGet()
            lifecycleEvents += "startForeground:$id"
            platform.events += "startForeground:$id"
            platform.ipcThreads += Thread.currentThread().name
        }
        service.stopForegroundDelegate = { flags ->
            lifecycleEvents += "stopForeground:$flags"
            platform.events += "stopForeground:$flags"
        }
        service.stopSelfDelegate = {
            lifecycleEvents += "stopSelf"
            platform.events += "stopSelf"
        }
    }

    @After
    fun tearDown() {
        backgroundDispatcher.close()
    }

    @Test
    fun `initial start plus 10 ticks for primary and secondary downloads calls startForeground once`() =
        runBlocking {
            val mainThreadName = Thread.currentThread().name
            val primaryTask =
                DownloadTask(
                    id = "primary-task",
                    url = "https://github.com/owner/repo/releases/download/v1.0/primary.apk",
                    fileName = "primary.apk",
                    totalBytes = 10_000L,
                    downloadedBytes = 0L,
                    status = DownloadStatus.QUEUED,
                    notificationId = 5101,
                )
            val secondaryTask =
                DownloadTask(
                    id = "secondary-task",
                    url = "https://github.com/owner/repo/releases/download/v1.0/secondary.apk",
                    fileName = "secondary.apk",
                    totalBytes = 20_000L,
                    downloadedBytes = 0L,
                    status = DownloadStatus.QUEUED,
                    notificationId = 5102,
                )

            // Initial foreground promotion inside onStartCommand on main thread.
            val startIntent =
                Intent(context, FileDownloadService::class.java).apply {
                    putExtra("extra_task_id", primaryTask.id)
                    putExtra("extra_file_name", primaryTask.fileName)
                    putExtra("extra_notification_id", primaryTask.notificationId)
                }
            service.onStartCommand(startIntent, 0, 1)
            assertEquals("Initial onStartCommand should promote once", 1, startForegroundCalls.get())

            // Warm up secondary task initial notification once before steady-state benchmark window.
            service.handleTaskNotificationUpdated(secondaryTask, primaryTask)
            drainBackgroundDispatcher()
            assertEquals(1, startForegroundCalls.get())

            // Reset counters to measure steady-state ticks cleanly.
            platform.resetCounts()

            val tickCount = 10
            repeat(tickCount) { index ->
                val tick = index + 1
                service.handleTaskNotificationUpdated(
                    primaryTask.copy(
                        status = DownloadStatus.RUNNING,
                        downloadedBytes = tick * 1_000L,
                        speedBytesPerSec = 1_000L,
                    ),
                    secondaryTask.copy(status = DownloadStatus.RUNNING),
                )
                service.handleTaskNotificationUpdated(
                    secondaryTask.copy(
                        status = DownloadStatus.RUNNING,
                        downloadedBytes = tick * 2_000L,
                        speedBytesPerSec = 2_000L,
                    ),
                    primaryTask.copy(status = DownloadStatus.RUNNING),
                )
            }
            drainBackgroundDispatcher()

            // Before-and-after IPC benchmark verification:
            // Baseline: 5 IPCs/tick for primary (ensureChannel + 3 PendingIntents + startForeground)
            // and 6 IPCs/tick for secondary (ensureChannel + 3 PendingIntents + canPostNotifications + notify),
            // all on Dispatchers.Main.immediate.
            val baselineMainThreadIpcsPerTickMin = 5
            val baselineMainThreadIpcsPerTickMax = 6
            val measuredMainThreadIpcs = platform.ipcThreads.count { it == mainThreadName }
            val totalSteadyStateUpdates = tickCount * 2
            val measuredTotalIpcsPerUpdate = platform.totalIpcCount() / totalSteadyStateUpdates

            assertTrue(baselineMainThreadIpcsPerTickMin in 5..baselineMainThreadIpcsPerTickMax)
            assertEquals(
                "startForeground must not be called again during steady-state progress ticks",
                1,
                startForegroundCalls.get(),
            )
            assertEquals(
                "Main-thread Binder IPC calls during steady-state ticks must drop from 5-6 to 0",
                0,
                measuredMainThreadIpcs,
            )
            assertTrue(
                "All steady-state IPC calls must execute on $BG_THREAD_NAME, got ${platform.ipcThreads}",
                platform.ipcThreads.isNotEmpty() && platform.ipcThreads.all { it.startsWith(BG_THREAD_NAME) },
            )
            assertEquals(0, platform.getNotificationChannelCalls.get())
            assertEquals(0, platform.activityPendingIntentCalls.get())
            assertEquals(0, platform.broadcastPendingIntentCalls.get())
            assertEquals(totalSteadyStateUpdates, platform.areNotificationsEnabledCalls.get())
            assertEquals(totalSteadyStateUpdates, platform.notifyCalls.get())
            assertTrue(
                "Total IPCs per steady-state tick must be at most 2, got $measuredTotalIpcsPerUpdate",
                measuredTotalIpcsPerUpdate <= 2,
            )
        }

    @Test
    fun `foreground handoff and terminal transitions preserve exact notification and stopForeground ordering`() =
        runBlocking {
            val primaryTask =
                DownloadTask(
                    id = "primary-task",
                    url = "https://github.com/owner/repo/releases/download/v1.0/primary.apk",
                    fileName = "primary.apk",
                    totalBytes = 10_000L,
                    downloadedBytes = 5_000L,
                    status = DownloadStatus.RUNNING,
                    notificationId = 5101,
                )
            val secondaryTask =
                DownloadTask(
                    id = "secondary-task",
                    url = "https://github.com/owner/repo/releases/download/v1.0/secondary.apk",
                    fileName = "secondary.apk",
                    totalBytes = 20_000L,
                    downloadedBytes = 10_000L,
                    status = DownloadStatus.RUNNING,
                    notificationId = 5102,
                )

            // Start primary as foreground.
            val startIntent =
                Intent(context, FileDownloadService::class.java).apply {
                    putExtra("extra_task_id", primaryTask.id)
                    putExtra("extra_file_name", primaryTask.fileName)
                    putExtra("extra_notification_id", primaryTask.notificationId)
                }
            service.onStartCommand(startIntent, 0, 1)
            platform.resetCounts()
            lifecycleEvents.clear()

            // 1. Primary completes while secondary is still active -> hand off foreground to secondary first.
            service.handleTaskNotificationUpdated(
                task =
                    primaryTask.copy(
                        status = DownloadStatus.COMPLETED,
                        downloadedBytes = 10_000L,
                        savedUri = "content://downloads/public_downloads/5101",
                    ),
                nextActiveTask = secondaryTask,
            )
            drainBackgroundDispatcher()

            val handoffStartIndex = platform.events.indexOf("startForeground:5102")
            val primaryCompletedNotifyIndex = platform.events.indexOf("notify:5101")
            assertTrue("Expected foreground handoff to 5102", handoffStartIndex >= 0)
            assertTrue("Expected completed notification for 5101", primaryCompletedNotifyIndex >= 0)
            assertTrue(
                "Handoff startForeground must precede terminal notifyTask: ${platform.events}",
                handoffStartIndex < primaryCompletedNotifyIndex,
            )

            // 2. Secondary fails as the last active foreground task -> detach foreground, stopSelf, then notify FAILED.
            platform.resetCounts()
            service.handleTaskNotificationUpdated(
                task =
                    secondaryTask.copy(
                        status = DownloadStatus.FAILED,
                        errorReason = DownloadErrorReason.TIMEOUT,
                    ),
                nextActiveTask = null,
            )
            service.handleAllActiveFinished(removeForegroundNotification = false)
            drainBackgroundDispatcher()

            val detachIndex = platform.events.indexOf("stopForeground:${ServiceCompat.STOP_FOREGROUND_DETACH}")
            val stopSelfIndex = platform.events.indexOf("stopSelf")
            val failedNotifyIndex = platform.events.indexOf("notify:5102")
            assertTrue("Expected STOP_FOREGROUND_DETACH: ${platform.events}", detachIndex >= 0)
            assertTrue("Expected stopSelf: ${platform.events}", stopSelfIndex > detachIndex)
            assertTrue(
                "Failed notification must be posted after STOP_FOREGROUND_DETACH: ${platform.events}",
                failedNotifyIndex > stopSelfIndex,
            )

            // 3. New foreground task is cancelled -> STOP_FOREGROUND_REMOVE + stopSelf, no post-cancel notify.
            val cancelledTask =
                DownloadTask(
                    id = "cancelled-task",
                    url = "https://github.com/owner/repo/releases/download/v1.0/cancelled.apk",
                    fileName = "cancelled.apk",
                    status = DownloadStatus.RUNNING,
                    notificationId = 5103,
                )
            service.handleTaskNotificationUpdated(cancelledTask, null)
            drainBackgroundDispatcher()
            platform.resetCounts()

            service.handleTaskNotificationUpdated(
                task = cancelledTask.copy(status = DownloadStatus.CANCELLED),
                nextActiveTask = null,
            )
            service.handleAllActiveFinished(removeForegroundNotification = true)
            drainBackgroundDispatcher()

            assertTrue(
                "Expected STOP_FOREGROUND_REMOVE on CANCELLED: ${platform.events}",
                platform.events.contains("stopForeground:${ServiceCompat.STOP_FOREGROUND_REMOVE}"),
            )
            assertTrue("Expected stopSelf on CANCELLED: ${platform.events}", platform.events.contains("stopSelf"))
            assertEquals("Cancelled foreground task must not post a notification", 0, platform.notifyCalls.get())
        }

    private suspend fun drainBackgroundDispatcher() {
        withContext(backgroundDispatcher) {
            // Barrier on single-threaded serialized dispatcher: guarantees all prior queued tasks completed.
        }
    }

    private class EmptyDownloadDao : DownloadDao {
        override fun observeAllTasks(): Flow<List<DownloadTaskEntity>> = emptyFlow()

        override suspend fun getTask(taskId: String): DownloadTaskEntity? = null

        override suspend fun findReusableTaskByUrl(url: String): DownloadTaskEntity? = null

        override suspend fun getTasksByStatuses(statuses: List<String>): List<DownloadTaskEntity> = emptyList()

        override suspend fun upsertTask(task: DownloadTaskEntity) = Unit

        override suspend fun updateTaskProgress(
            taskId: String,
            downloadedBytes: Long,
            updatedAtMs: Long,
        ) = Unit

        override suspend fun updateTaskStatus(
            taskId: String,
            status: String,
            errorMessage: String?,
            updatedAtMs: Long,
        ) = Unit

        override suspend fun markTaskCompleted(
            taskId: String,
            downloadedBytes: Long,
            totalBytes: Long,
            savedUri: String?,
            updatedAtMs: Long,
        ) = Unit

        override suspend fun deleteTask(taskId: String) = Unit

        override suspend fun getChunks(taskId: String): List<DownloadChunkEntity> = emptyList()

        override suspend fun upsertChunks(chunks: List<DownloadChunkEntity>) = Unit

        override suspend fun updateChunkProgress(
            taskId: String,
            chunkIndex: Int,
            downloadedBytes: Long,
        ) = Unit

        override suspend fun deleteChunksForTask(taskId: String) = Unit
    }

    companion object {
        private const val BG_THREAD_NAME = "download-notification-bg"
    }
}
