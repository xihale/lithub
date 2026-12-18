package com.lithub.android.download

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lithub.android.core.data.download.FileDownloadController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class DownloadNotificationActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var downloadController: FileDownloadController

    override fun onReceive(context: Context, intent: Intent?) {
        val taskId = intent?.getStringExtra(EXTRA_TASK_ID)?.takeIf { it.isNotBlank() } ?: return
        when (intent.action) {
            ACTION_PAUSE -> downloadController.pause(taskId)
            ACTION_RESUME -> downloadController.resume(taskId)
            ACTION_RETRY -> downloadController.retry(taskId)
            ACTION_CANCEL -> downloadController.cancel(taskId)
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.lithub.android.download.ACTION_PAUSE"
        const val ACTION_RESUME = "com.lithub.android.download.ACTION_RESUME"
        const val ACTION_RETRY = "com.lithub.android.download.ACTION_RETRY"
        const val ACTION_CANCEL = "com.lithub.android.download.ACTION_CANCEL"
        const val EXTRA_TASK_ID = "extra_task_id"
    }
}
