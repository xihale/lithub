package com.lithub.android.download

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

@AndroidEntryPoint
class DownloadNotificationActionReceiver : BroadcastReceiver() {
    @Inject
    lateinit var downloadController: AndroidFileDownloadController

    override fun onReceive(
        context: Context,
        intent: Intent?,
    ) {
        val taskId = intent?.getStringExtra(EXTRA_TASK_ID)?.takeIf { it.isNotBlank() } ?: return
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                withTimeoutOrNull(ACTION_TIMEOUT_MS) {
                    when (action) {
                        ACTION_PAUSE -> downloadController.pauseAndWait(taskId)
                        ACTION_RESUME -> downloadController.resumeAndWait(taskId)
                        ACTION_RETRY -> downloadController.retryAndWait(taskId)
                        ACTION_CANCEL -> downloadController.cancelAndWait(taskId)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.lithub.android.download.ACTION_PAUSE"
        const val ACTION_RESUME = "com.lithub.android.download.ACTION_RESUME"
        const val ACTION_RETRY = "com.lithub.android.download.ACTION_RETRY"
        const val ACTION_CANCEL = "com.lithub.android.download.ACTION_CANCEL"
        const val EXTRA_TASK_ID = "extra_task_id"

        private const val ACTION_TIMEOUT_MS = 8_000L
        private val SUPPORTED_ACTIONS = setOf(ACTION_PAUSE, ACTION_RESUME, ACTION_RETRY, ACTION_CANCEL)
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
