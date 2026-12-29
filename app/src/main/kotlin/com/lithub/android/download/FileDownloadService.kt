package com.lithub.android.download

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.lithub.android.core.model.DownloadStatus
import com.lithub.android.core.model.DownloadTask
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class FileDownloadService : Service() {
    @Inject
    lateinit var controller: AndroidFileDownloadController

    @Inject
    lateinit var notificationManager: DownloadNotificationManager

    internal var notificationDispatcher: CoroutineDispatcher =
        Dispatchers.IO.limitedParallelism(1)

    internal var startForegroundDelegate: (Int, Notification, Int) -> Unit = { id, notification, serviceType ->
        ServiceCompat.startForeground(this, id, notification, serviceType)
    }

    internal var stopForegroundDelegate: (Int) -> Unit = { flags ->
        ServiceCompat.stopForeground(this, flags)
    }

    internal var stopSelfDelegate: () -> Unit = {
        stopSelf()
    }

    private val serviceJob = SupervisorJob()
    private val serviceScope by lazy { CoroutineScope(serviceJob + notificationDispatcher) }

    @Volatile
    private var foregroundNotificationId: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager.ensureChannel()
        controller.bindServiceCallbacks(
            onTaskNotificationUpdated = ::handleTaskNotificationUpdated,
            onAllActiveFinished = ::handleAllActiveFinished,
        )
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val taskId = intent?.getStringExtra(EXTRA_TASK_ID)
        val fileName = intent?.getStringExtra(EXTRA_FILE_NAME).orEmpty().ifBlank { "Download" }
        val notificationId =
            intent?.getIntExtra(
                EXTRA_NOTIFICATION_ID,
                DownloadNotificationManager.NOTIFICATION_ID_BASE,
            ) ?: DownloadNotificationManager.NOTIFICATION_ID_BASE

        if (foregroundNotificationId == null) {
            val placeholder =
                DownloadTask(
                    id = taskId.orEmpty(),
                    url = "",
                    fileName = fileName,
                    status = DownloadStatus.QUEUED,
                    notificationId = notificationId,
                )
            promoteToForeground(placeholder)
        }

        if (!taskId.isNullOrBlank()) {
            controller.startExecutionFromService(taskId)
        } else {
            serviceScope.launch {
                if (!controller.hasActiveJobs()) {
                    stopForegroundAndSelf(removeForegroundNotification = true)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(
        startId: Int,
        fgsType: Int,
    ) {
        Timber.w("FileDownloadService hit foreground timeout; pausing active downloads cleanly")
        controller.pauseAllActive()
        handleAllActiveFinished(removeForegroundNotification = false)
    }

    override fun onDestroy() {
        controller.unbindServiceCallbacks()
        serviceJob.cancel()
        super.onDestroy()
    }

    internal fun handleTaskNotificationUpdated(
        task: DownloadTask,
        nextActiveTask: DownloadTask?,
    ) {
        serviceScope.launch {
            if (task.isActive) {
                if (foregroundNotificationId == null) {
                    promoteToForeground(task)
                } else {
                    notificationManager.notifyTask(task)
                }
            } else {
                val wasForegroundTask = foregroundNotificationId == task.notificationId
                if (wasForegroundTask && nextActiveTask != null) {
                    // Hand off foreground binding to another active download before updating this one
                    promoteToForeground(nextActiveTask)
                    if (task.status == DownloadStatus.CANCELLED) {
                        notificationManager.clearTaskCache(task.id)
                        notificationManager.cancel(task.notificationId)
                    } else {
                        notificationManager.notifyTask(task)
                    }
                } else if (wasForegroundTask) {
                    val shouldRemove = task.status == DownloadStatus.CANCELLED
                    if (shouldRemove) {
                        notificationManager.clearTaskCache(task.id)
                    }
                    stopForegroundAndSelf(removeForegroundNotification = shouldRemove)
                    if (!shouldRemove) {
                        notificationManager.notifyTask(task)
                    }
                } else {
                    if (task.status == DownloadStatus.CANCELLED) {
                        notificationManager.clearTaskCache(task.id)
                        notificationManager.cancel(task.notificationId)
                    } else {
                        notificationManager.notifyTask(task)
                    }
                }
            }
        }
    }

    internal fun handleAllActiveFinished(removeForegroundNotification: Boolean) {
        serviceScope.launch {
            stopForegroundAndSelf(removeForegroundNotification = removeForegroundNotification)
        }
    }

    private fun stopForegroundAndSelf(removeForegroundNotification: Boolean) {
        if (foregroundNotificationId != null) {
            val flags =
                if (removeForegroundNotification) {
                    ServiceCompat.STOP_FOREGROUND_REMOVE
                } else {
                    ServiceCompat.STOP_FOREGROUND_DETACH
                }
            stopForegroundDelegate(flags)
            foregroundNotificationId = null
        }
        stopSelfDelegate()
    }

    private fun promoteToForeground(task: DownloadTask) {
        val notification = notificationManager.buildNotification(task)
        val serviceType =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
        runCatching {
            startForegroundDelegate(task.notificationId, notification, serviceType)
            foregroundNotificationId = task.notificationId
        }.fold(
            onSuccess = {},
            onFailure = { error ->
                Timber.e(error, "Failed to start foreground for download %s", task.id)
                notificationManager.notifyTask(task)
            },
        )
    }

    companion object {
        private const val EXTRA_TASK_ID = "extra_task_id"
        private const val EXTRA_FILE_NAME = "extra_file_name"
        private const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

        fun startForTask(
            context: Context,
            taskId: String,
            fileName: String,
            notificationId: Int,
        ) {
            val intent =
                Intent(context, FileDownloadService::class.java).apply {
                    putExtra(EXTRA_TASK_ID, taskId)
                    putExtra(EXTRA_FILE_NAME, fileName)
                    putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
