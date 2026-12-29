package com.lithub.android.download

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.model.DownloadErrorReason
import com.lithub.android.core.model.DownloadStatus
import com.lithub.android.core.model.DownloadTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class DownloadNotificationManagerTest {
    private lateinit var context: Application
    private lateinit var platform: RecordingNotificationPlatform
    private lateinit var manager: DownloadNotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        platform = RecordingNotificationPlatform(context)
        manager = DownloadNotificationManager(context, platform)
    }

    @Test
    fun `10 progress rebuilds query channel once and create PendingIntents once per action until terminal eviction`() {
        val baseTask =
            DownloadTask(
                id = "task-1",
                url = "https://github.com/owner/repo/releases/download/v1.0/app.apk",
                fileName = "app.apk",
                totalBytes = 10_000L,
                downloadedBytes = 1_000L,
                speedBytesPerSec = 500L,
                status = DownloadStatus.RUNNING,
                notificationId = 5101,
            )

        repeat(10) { tick ->
            val notification =
                manager.buildNotification(
                    baseTask.copy(downloadedBytes = (tick + 1) * 1_000L),
                )
            assertEquals(DownloadNotificationManager.CHANNEL_ID, notification.channelId)
        }

        assertEquals(
            "getNotificationChannel should run once across 10 rebuilds",
            1,
            platform.getNotificationChannelCalls.get(),
        )
        assertEquals(
            "createNotificationChannel should run once",
            1,
            platform.createNotificationChannelCalls.get(),
        )
        assertEquals(
            "Content PendingIntent should be created once across 10 rebuilds",
            1,
            platform.activityPendingIntentCalls.get(),
        )
        assertEquals(
            "PAUSE and CANCEL PendingIntents should each be created once across 10 rebuilds",
            2,
            platform.broadcastPendingIntentCalls.get(),
        )

        // Transition to terminal COMPLETED: OPEN intent created once (reused for content + action), then evicted.
        val completedNotification =
            manager.buildNotification(
                baseTask.copy(
                    status = DownloadStatus.COMPLETED,
                    downloadedBytes = 10_000L,
                    savedUri = "content://downloads/public_downloads/123",
                ),
            )
        assertEquals(DownloadNotificationManager.CHANNEL_ID, completedNotification.channelId)
        assertEquals(1, platform.getNotificationChannelCalls.get())
        assertEquals(2, platform.activityPendingIntentCalls.get())

        // After terminal eviction, rebuilding the same task ID must recreate PendingIntents.
        manager.buildNotification(baseTask.copy(status = DownloadStatus.RUNNING))
        assertEquals(1, platform.getNotificationChannelCalls.get())
        assertEquals(3, platform.activityPendingIntentCalls.get())
        assertEquals(4, platform.broadcastPendingIntentCalls.get())
    }

    @Test
    fun `FAILED and CANCELLED terminal states evict cached PendingIntents`() {
        val runningTask =
            DownloadTask(
                id = "task-evict",
                url = "https://github.com/owner/repo/releases/download/v1.0/archive.zip",
                fileName = "archive.zip",
                totalBytes = 10_000L,
                downloadedBytes = 4_000L,
                status = DownloadStatus.RUNNING,
                notificationId = 5102,
            )

        manager.buildNotification(runningTask)
        assertEquals(1, platform.activityPendingIntentCalls.get())
        assertEquals(2, platform.broadcastPendingIntentCalls.get())

        // FAILED reuses cached CONTENT + CANCEL and creates RETRY once, then evicts cache.
        manager.buildNotification(
            runningTask.copy(
                status = DownloadStatus.FAILED,
                errorReason = DownloadErrorReason.NETWORK_UNAVAILABLE,
            ),
        )
        assertEquals(1, platform.activityPendingIntentCalls.get())
        assertEquals(3, platform.broadcastPendingIntentCalls.get())

        // Rebuilding after FAILED recreates CONTENT, PAUSE, and CANCEL.
        manager.buildNotification(runningTask)
        assertEquals(2, platform.activityPendingIntentCalls.get())
        assertEquals(5, platform.broadcastPendingIntentCalls.get())

        // CANCELLED via notifyTask evicts cache and cancels notification.
        manager.notifyTask(runningTask.copy(status = DownloadStatus.CANCELLED))
        assertEquals(1, platform.cancelCalls.get())

        // Rebuilding after CANCELLED recreates CONTENT, PAUSE, and CANCEL.
        manager.buildNotification(runningTask)
        assertEquals(3, platform.activityPendingIntentCalls.get())
        assertEquals(7, platform.broadcastPendingIntentCalls.get())
    }

    @Test
    fun `steady-state notifyTask executes at most canPostNotifications plus notify IPCs per tick`() {
        val task =
            DownloadTask(
                id = "task-steady",
                url = "https://github.com/owner/repo/releases/download/v1.0/steady.bin",
                fileName = "steady.bin",
                totalBytes = 10_000L,
                downloadedBytes = 0L,
                status = DownloadStatus.QUEUED,
                notificationId = 5103,
            )

        // Warm up initial channel + PendingIntents on initial notification.
        manager.buildNotification(task)
        platform.resetCounts()

        repeat(10) { tick ->
            val beforeTickTotal = platform.totalIpcCount()
            manager.notifyTask(
                task.copy(
                    status = DownloadStatus.RUNNING,
                    downloadedBytes = (tick + 1) * 1_000L,
                    speedBytesPerSec = 1_000L,
                ),
            )
            val tickIpcs = platform.totalIpcCount() - beforeTickTotal
            assertTrue(
                "Expected at most 2 IPCs (canPostNotifications + notify) per steady-state tick, got $tickIpcs",
                tickIpcs <= 2,
            )
        }

        assertEquals(0, platform.getNotificationChannelCalls.get())
        assertEquals(0, platform.createNotificationChannelCalls.get())
        assertEquals(0, platform.activityPendingIntentCalls.get())
        assertEquals(0, platform.broadcastPendingIntentCalls.get())
        assertEquals(10, platform.areNotificationsEnabledCalls.get())
        assertEquals(10, platform.notifyCalls.get())
    }
}

internal class RecordingNotificationPlatform(
    private val context: Context,
) : DownloadNotificationPlatform {
    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    val getNotificationChannelCalls = AtomicInteger(0)
    val createNotificationChannelCalls = AtomicInteger(0)
    val areNotificationsEnabledCalls = AtomicInteger(0)
    val notifyCalls = AtomicInteger(0)
    val cancelCalls = AtomicInteger(0)
    val activityPendingIntentCalls = AtomicInteger(0)
    val broadcastPendingIntentCalls = AtomicInteger(0)
    val ipcThreads = CopyOnWriteArrayList<String>()
    val events = CopyOnWriteArrayList<String>()

    fun resetCounts() {
        getNotificationChannelCalls.set(0)
        createNotificationChannelCalls.set(0)
        areNotificationsEnabledCalls.set(0)
        notifyCalls.set(0)
        cancelCalls.set(0)
        activityPendingIntentCalls.set(0)
        broadcastPendingIntentCalls.set(0)
        ipcThreads.clear()
        events.clear()
    }

    fun totalIpcCount(): Int =
        getNotificationChannelCalls.get() +
            createNotificationChannelCalls.get() +
            areNotificationsEnabledCalls.get() +
            notifyCalls.get() +
            cancelCalls.get() +
            activityPendingIntentCalls.get() +
            broadcastPendingIntentCalls.get()

    override fun getNotificationChannel(channelId: String): NotificationChannel? {
        getNotificationChannelCalls.incrementAndGet()
        ipcThreads += Thread.currentThread().name
        events += "getNotificationChannel:$channelId"
        return notificationManager.getNotificationChannel(channelId)
    }

    override fun createNotificationChannel(channel: NotificationChannel) {
        createNotificationChannelCalls.incrementAndGet()
        ipcThreads += Thread.currentThread().name
        events += "createNotificationChannel:${channel.id}"
        notificationManager.createNotificationChannel(channel)
    }

    override fun areNotificationsEnabled(): Boolean {
        areNotificationsEnabledCalls.incrementAndGet()
        ipcThreads += Thread.currentThread().name
        events += "areNotificationsEnabled"
        return notificationManager.areNotificationsEnabled()
    }

    override fun notify(
        notificationId: Int,
        notification: Notification,
    ) {
        notifyCalls.incrementAndGet()
        ipcThreads += Thread.currentThread().name
        events += "notify:$notificationId"
        notificationManager.notify(notificationId, notification)
    }

    override fun cancel(notificationId: Int) {
        cancelCalls.incrementAndGet()
        ipcThreads += Thread.currentThread().name
        events += "cancel:$notificationId"
        notificationManager.cancel(notificationId)
    }

    override fun createActivityPendingIntent(
        requestCode: Int,
        intent: Intent,
        flags: Int,
    ): PendingIntent {
        activityPendingIntentCalls.incrementAndGet()
        ipcThreads += Thread.currentThread().name
        events += "pendingIntentActivity:$requestCode"
        return PendingIntent.getActivity(context, requestCode, intent, flags)
    }

    override fun createBroadcastPendingIntent(
        requestCode: Int,
        intent: Intent,
        flags: Int,
    ): PendingIntent {
        broadcastPendingIntentCalls.incrementAndGet()
        ipcThreads += Thread.currentThread().name
        events += "pendingIntentBroadcast:$requestCode"
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }
}
