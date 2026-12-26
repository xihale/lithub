package com.lithub.android.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.lithub.android.MainActivity
import com.lithub.android.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts Android 16 Live Updates (`Notification.ProgressStyle` + `setRequestPromotedOngoing`)
 * for GitHub sync and CI/Actions workflow progress, with graceful ongoing progress
 * notification fallback on Android 8–15.
 */
@Singleton
class LitHubLiveUpdateManager
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        private val notificationManager: NotificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        fun canPostNotifications(): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted =
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }
            return notificationManager.areNotificationsEnabled()
        }

        fun canPostPromotedLiveUpdates(): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
                notificationManager.canPostPromotedNotifications()

        fun showSyncProgress(
            stepLabel: String,
            progress: Int,
            maxProgress: Int = 100,
            isCompleted: Boolean = false,
            isSuccess: Boolean = true,
        ) {
            showProgressNotification(
                notificationId = NOTIFICATION_ID_SYNC,
                title =
                    if (isCompleted) {
                        if (isSuccess) "LitHub synced" else "LitHub sync failed"
                    } else {
                        "Syncing GitHub"
                    },
                subtitle = stepLabel,
                shortChipText =
                    if (isCompleted) {
                        if (isSuccess) "Synced" else "Failed"
                    } else {
                        "${((progress.coerceIn(0, maxProgress) * 100) / maxProgress.coerceAtLeast(1))}%"
                    },
                progress = progress,
                maxProgress = maxProgress,
                isCompleted = isCompleted,
                deepLinkUri = "lithub://tab/today",
            )
        }

        fun showWorkflowProgress(
            runId: Long,
            repoFullName: String,
            workflowName: String,
            statusLabel: String,
            progress: Int,
            maxProgress: Int = 100,
            isCompleted: Boolean = false,
            isSuccess: Boolean = true,
        ) {
            val id =
                NOTIFICATION_ID_WORKFLOW_BASE +
                    Math.floorMod(runId, NOTIFICATION_ID_WORKFLOW_RANGE.toLong()).toInt()
            showProgressNotification(
                notificationId = id,
                title = "$workflowName · $repoFullName",
                subtitle = statusLabel,
                shortChipText =
                    when {
                        !isCompleted -> "CI ${progress.coerceIn(0, 100)}%"
                        isSuccess -> "CI Passed"
                        else -> "CI Failed"
                    },
                progress = progress,
                maxProgress = maxProgress,
                isCompleted = isCompleted,
                deepLinkUri = "https://github.com/$repoFullName/actions/runs/$runId",
            )
        }

        fun dismiss(notificationId: Int = NOTIFICATION_ID_SYNC) {
            notificationManager.cancel(notificationId)
        }

        private fun showProgressNotification(
            notificationId: Int,
            title: String,
            subtitle: String,
            shortChipText: String,
            progress: Int,
            maxProgress: Int,
            isCompleted: Boolean,
            deepLinkUri: String,
        ) {
            if (!canPostNotifications()) return
            ensureChannel()

            val clampedMax = maxProgress.coerceAtLeast(1)
            val clampedProgress = progress.coerceIn(0, clampedMax)

            val tapIntent =
                Intent(Intent.ACTION_VIEW, deepLinkUri.toUri(), context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val contentIntent =
                PendingIntent.getActivity(
                    context,
                    notificationId,
                    tapIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                val progressStyle =
                    Notification
                        .ProgressStyle()
                        .setProgress(clampedProgress)
                        .setStyledByProgress(true)
                val notification =
                    Notification
                        .Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_launcher_monochrome)
                        .setContentTitle(title)
                        .setContentText(subtitle)
                        .setContentIntent(contentIntent)
                        .setOngoing(!isCompleted)
                        .setAutoCancel(isCompleted)
                        .setOnlyAlertOnce(true)
                        .setShortCriticalText(shortChipText)
                        .setStyle(progressStyle)
                        .apply {
                            if (!isCompleted) {
                                addExtras(
                                    Bundle().apply {
                                        putBoolean("android.requestPromotedOngoing", true)
                                    },
                                )
                            }
                        }.build()
                notificationManager.notify(notificationId, notification)
            } else {
                val notification =
                    NotificationCompat
                        .Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_launcher_monochrome)
                        .setContentTitle(title)
                        .setContentText(subtitle)
                        .setContentIntent(contentIntent)
                        .setOngoing(!isCompleted)
                        .setAutoCancel(isCompleted)
                        .setOnlyAlertOnce(true)
                        .setProgress(clampedMax, clampedProgress, false)
                        .build()
                notificationManager.notify(notificationId, notification)
            }
        }

        private fun ensureChannel() {
            val existing = notificationManager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return
            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    "Live Updates",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Live progress updates for GitHub sync and Actions workflows"
                    setShowBadge(false)
                }
            notificationManager.createNotificationChannel(channel)
        }

        companion object {
            const val CHANNEL_ID = "lithub_live_updates"
            const val NOTIFICATION_ID_SYNC = 6100
            const val NOTIFICATION_ID_WORKFLOW_BASE = 6200
            const val NOTIFICATION_ID_WORKFLOW_RANGE = 800 // 6200..6999
        }
    }
