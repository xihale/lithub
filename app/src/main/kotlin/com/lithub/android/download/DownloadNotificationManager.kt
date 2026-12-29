package com.lithub.android.download

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.Formatter
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.lithub.android.MainActivity
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.model.DownloadErrorReason
import com.lithub.android.core.model.DownloadStatus
import com.lithub.android.core.model.DownloadTask
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

internal interface DownloadNotificationPlatform {
    fun getNotificationChannel(channelId: String): NotificationChannel?

    fun createNotificationChannel(channel: NotificationChannel)

    fun areNotificationsEnabled(): Boolean

    fun notify(
        notificationId: Int,
        notification: Notification,
    )

    fun cancel(notificationId: Int)

    fun createActivityPendingIntent(
        requestCode: Int,
        intent: Intent,
        flags: Int,
    ): PendingIntent

    fun createBroadcastPendingIntent(
        requestCode: Int,
        intent: Intent,
        flags: Int,
    ): PendingIntent
}

private class AndroidDownloadNotificationPlatform(
    private val context: Context,
) : DownloadNotificationPlatform {
    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    override fun getNotificationChannel(channelId: String): NotificationChannel? =
        notificationManager.getNotificationChannel(channelId)

    override fun createNotificationChannel(channel: NotificationChannel) {
        notificationManager.createNotificationChannel(channel)
    }

    override fun areNotificationsEnabled(): Boolean = notificationManager.areNotificationsEnabled()

    override fun notify(
        notificationId: Int,
        notification: Notification,
    ) {
        notificationManager.notify(notificationId, notification)
    }

    override fun cancel(notificationId: Int) {
        notificationManager.cancel(notificationId)
    }

    override fun createActivityPendingIntent(
        requestCode: Int,
        intent: Intent,
        flags: Int,
    ): PendingIntent = PendingIntent.getActivity(context, requestCode, intent, flags)

    override fun createBroadcastPendingIntent(
        requestCode: Int,
        intent: Intent,
        flags: Int,
    ): PendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)
}

private data class PendingIntentCacheKey(
    val actionKey: String,
    val notificationId: Int,
)

private val DownloadStatus.isTerminal: Boolean
    get() =
        this == DownloadStatus.COMPLETED ||
            this == DownloadStatus.FAILED ||
            this == DownloadStatus.CANCELLED

private fun ConcurrentHashMap<String, ConcurrentHashMap<PendingIntentCacheKey, PendingIntent>>.getOrPutPendingIntent(
    taskId: String,
    key: PendingIntentCacheKey,
    factory: () -> PendingIntent,
): PendingIntent {
    if (taskId.isBlank()) return factory()
    val taskCache = computeIfAbsent(taskId) { ConcurrentHashMap() }
    return taskCache.computeIfAbsent(key) { factory() }
}

@Singleton
class DownloadNotificationManager
    internal constructor(
        private val context: Context,
        private val platform: DownloadNotificationPlatform,
    ) {
        @Inject
        constructor(
            @ApplicationContext context: Context,
        ) : this(
            context = context,
            platform = AndroidDownloadNotificationPlatform(context),
        )

        private val channelEnsured = AtomicBoolean(false)
        private val channelLock = Any()
        private val pendingIntentCache =
            ConcurrentHashMap<String, ConcurrentHashMap<PendingIntentCacheKey, PendingIntent>>()

        fun ensureChannel() {
            if (channelEnsured.get()) return
            synchronized(channelLock) {
                if (channelEnsured.get()) return
                val existing = platform.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
                    val channel =
                        NotificationChannel(
                            CHANNEL_ID,
                            context.getString(R.string.download_channel_name),
                            NotificationManager.IMPORTANCE_LOW,
                        ).apply {
                            description = context.getString(R.string.download_channel_description)
                            setShowBadge(false)
                        }
                    platform.createNotificationChannel(channel)
                }
                channelEnsured.set(true)
            }
        }

        fun canPostNotifications(): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted =
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }
            return platform.areNotificationsEnabled()
        }

        fun buildNotification(task: DownloadTask): Notification {
            ensureChannel()

            val isOngoing =
                task.status == DownloadStatus.QUEUED ||
                    task.status == DownloadStatus.RUNNING ||
                    task.status == DownloadStatus.PAUSED

            val builder =
                NotificationCompat
                    .Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_monochrome)
                    .setContentTitle(task.fileName)
                    .setContentText(formatStatusLine(task))
                    .setOngoing(isOngoing)
                    .setAutoCancel(task.status == DownloadStatus.COMPLETED)
                    .setOnlyAlertOnce(true)
                    .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(buildContentIntent(task))

            when (task.status) {
                DownloadStatus.QUEUED -> {
                    builder.setProgress(100, task.progressPercent, true)
                    builder.addAction(
                        0,
                        context.getString(R.string.download_action_pause),
                        buildActionPendingIntent(
                            taskId = task.id,
                            notificationId = task.notificationId,
                            action = DownloadNotificationActionReceiver.ACTION_PAUSE,
                            requestCodeOffset = 1,
                        ),
                    )
                    builder.addAction(
                        0,
                        context.getString(R.string.download_action_cancel),
                        buildActionPendingIntent(
                            taskId = task.id,
                            notificationId = task.notificationId,
                            action = DownloadNotificationActionReceiver.ACTION_CANCEL,
                            requestCodeOffset = 2,
                        ),
                    )
                }

                DownloadStatus.RUNNING -> {
                    builder.setProgress(100, task.progressPercent, task.isIndeterminate)
                    builder.addAction(
                        0,
                        context.getString(R.string.download_action_pause),
                        buildActionPendingIntent(
                            taskId = task.id,
                            notificationId = task.notificationId,
                            action = DownloadNotificationActionReceiver.ACTION_PAUSE,
                            requestCodeOffset = 1,
                        ),
                    )
                    builder.addAction(
                        0,
                        context.getString(R.string.download_action_cancel),
                        buildActionPendingIntent(
                            taskId = task.id,
                            notificationId = task.notificationId,
                            action = DownloadNotificationActionReceiver.ACTION_CANCEL,
                            requestCodeOffset = 2,
                        ),
                    )
                }

                DownloadStatus.PAUSED -> {
                    builder.setProgress(100, task.progressPercent, task.isIndeterminate)
                    builder.addAction(
                        0,
                        context.getString(R.string.download_action_resume),
                        buildActionPendingIntent(
                            taskId = task.id,
                            notificationId = task.notificationId,
                            action = DownloadNotificationActionReceiver.ACTION_RESUME,
                            requestCodeOffset = 3,
                        ),
                    )
                    builder.addAction(
                        0,
                        context.getString(R.string.download_action_cancel),
                        buildActionPendingIntent(
                            taskId = task.id,
                            notificationId = task.notificationId,
                            action = DownloadNotificationActionReceiver.ACTION_CANCEL,
                            requestCodeOffset = 2,
                        ),
                    )
                }

                DownloadStatus.FAILED -> {
                    builder.setProgress(0, 0, false)
                    builder.addAction(
                        0,
                        context.getString(R.string.download_action_retry),
                        buildActionPendingIntent(
                            taskId = task.id,
                            notificationId = task.notificationId,
                            action = DownloadNotificationActionReceiver.ACTION_RETRY,
                            requestCodeOffset = 4,
                        ),
                    )
                    builder.addAction(
                        0,
                        context.getString(R.string.download_action_cancel),
                        buildActionPendingIntent(
                            taskId = task.id,
                            notificationId = task.notificationId,
                            action = DownloadNotificationActionReceiver.ACTION_CANCEL,
                            requestCodeOffset = 2,
                        ),
                    )
                }

                DownloadStatus.COMPLETED -> {
                    builder.setProgress(0, 0, false)
                    val openIntent = buildOpenFilePendingIntent(task)
                    if (openIntent != null) {
                        builder.addAction(
                            0,
                            context.getString(R.string.download_action_open),
                            openIntent,
                        )
                    }
                }

                DownloadStatus.CANCELLED -> {
                    builder.setProgress(0, 0, false)
                }
            }

            val notification = builder.build()
            if (task.status.isTerminal) {
                clearTaskCache(task.id)
            }
            return notification
        }

        fun notifyTask(task: DownloadTask) {
            if (!canPostNotifications()) {
                if (task.status.isTerminal) {
                    clearTaskCache(task.id)
                }
                return
            }
            if (task.status == DownloadStatus.CANCELLED) {
                clearTaskCache(task.id)
                cancel(task.notificationId)
                return
            }
            platform.notify(task.notificationId, buildNotification(task))
        }

        fun cancel(notificationId: Int) {
            pendingIntentCache.entries.forEach { (taskId, entries) ->
                entries.keys.removeIf { it.notificationId == notificationId }
                if (entries.isEmpty()) {
                    pendingIntentCache.remove(taskId, entries)
                }
            }
            platform.cancel(notificationId)
        }

        internal fun clearTaskCache(taskId: String) {
            if (taskId.isNotBlank()) {
                pendingIntentCache.remove(taskId)
            }
        }

        private fun formatStatusLine(task: DownloadTask): String {
            val downloadedText = Formatter.formatShortFileSize(context, task.downloadedBytes.coerceAtLeast(0L))
            val totalText =
                if (task.totalBytes > 0L) {
                    Formatter.formatShortFileSize(context, task.totalBytes)
                } else {
                    null
                }
            val sizePart = if (totalText != null) "$downloadedText / $totalText" else downloadedText

            return when (task.status) {
                DownloadStatus.QUEUED -> context.getString(R.string.download_status_queued)
                DownloadStatus.RUNNING -> {
                    val parts = mutableListOf<String>()
                    if (!task.isIndeterminate) {
                        parts += "${task.progressPercent}%"
                    }
                    parts += sizePart
                    if (task.speedBytesPerSec > 0L) {
                        val speedText = Formatter.formatShortFileSize(context, task.speedBytesPerSec)
                        parts += "$speedText/s"
                    }
                    if (task.threadCount > 1) {
                        parts += context.getString(R.string.download_threads_badge, task.threadCount)
                    }
                    parts.joinToString(" · ")
                }

                DownloadStatus.PAUSED -> {
                    val progressPart = if (!task.isIndeterminate) "${task.progressPercent}% · $sizePart" else sizePart
                    context.getString(R.string.download_status_paused, progressPart)
                }

                DownloadStatus.COMPLETED -> {
                    val finalSize =
                        Formatter.formatShortFileSize(
                            context,
                            (if (task.totalBytes > 0L) task.totalBytes else task.downloadedBytes).coerceAtLeast(0L),
                        )
                    context.getString(R.string.download_status_completed, finalSize)
                }

                DownloadStatus.FAILED -> {
                    val reason = task.errorReason
                    if (reason != null && reason != DownloadErrorReason.UNKNOWN) {
                        context.getString(R.string.download_status_failed_reason, reason.resolve(context))
                    } else {
                        context.getString(R.string.download_status_failed)
                    }
                }

                DownloadStatus.CANCELLED -> ""
            }
        }

        private fun buildContentIntent(task: DownloadTask): PendingIntent {
            if (task.status == DownloadStatus.COMPLETED) {
                buildOpenFilePendingIntent(task)?.let { return it }
            }
            return pendingIntentCache.getOrPutPendingIntent(
                taskId = task.id,
                key = PendingIntentCacheKey(actionKey = ACTION_KEY_CONTENT, notificationId = task.notificationId),
            ) {
                val openAppIntent =
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                platform.createActivityPendingIntent(
                    requestCode = task.notificationId * 10,
                    intent = openAppIntent,
                    flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
        }

        private fun buildOpenFilePendingIntent(task: DownloadTask): PendingIntent? {
            val rawUri = task.savedUri?.takeIf { it.isNotBlank() } ?: return null
            val uri = runCatching { rawUri.toUri() }.getOrNull() ?: return null
            return pendingIntentCache.getOrPutPendingIntent(
                taskId = task.id,
                key =
                    PendingIntentCacheKey(
                        actionKey = "$ACTION_KEY_OPEN:$rawUri",
                        notificationId = task.notificationId,
                    ),
            ) {
                val viewIntent =
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "*/*")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                platform.createActivityPendingIntent(
                    requestCode = task.notificationId * 10 + 5,
                    intent = viewIntent,
                    flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
        }

        private fun buildActionPendingIntent(
            taskId: String,
            notificationId: Int,
            action: String,
            requestCodeOffset: Int,
        ): PendingIntent =
            pendingIntentCache.getOrPutPendingIntent(
                taskId = taskId,
                key = PendingIntentCacheKey(actionKey = action, notificationId = notificationId),
            ) {
                val intent =
                    Intent(context, DownloadNotificationActionReceiver::class.java).apply {
                        this.action = action
                        putExtra(DownloadNotificationActionReceiver.EXTRA_TASK_ID, taskId)
                    }
                platform.createBroadcastPendingIntent(
                    requestCode = notificationId * 10 + requestCodeOffset,
                    intent = intent,
                    flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }

        companion object {
            const val CHANNEL_ID = "lithub_file_downloads"
            const val NOTIFICATION_ID_BASE = 5100
            const val NOTIFICATION_ID_RANGE = 900 // 5100..5999
            private const val ACTION_KEY_CONTENT = "CONTENT"
            private const val ACTION_KEY_OPEN = "OPEN"
        }
    }
