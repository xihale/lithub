package com.lithub.android.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lithub.android.MainActivity
import com.lithub.android.R
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.TokenRefreshResult
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.widget.LitHubWidgetUpdater
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import timber.log.Timber
import java.util.concurrent.TimeUnit

@HiltWorker
class LitHubSyncWorker
@AssistedInject
constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val repository: LitHubRepository,
    private val preferences: UserPreferencesDataStore,
    private val tokenRefresher: TokenRefresher,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        if (preferences.getAccessToken().isNullOrBlank()) {
            return Result.success()
        }

        if (tokenRefresher.refreshIfExpiringSoon() == TokenRefreshResult.PermanentFailure) {
            Timber.w("LitHubSyncWorker stopping: session permanently expired")
            return Result.success()
        }

        // Best-effort replay of queued offline actions whenever background sync runs
        runCatching {
            repository
                .replayPendingActions()
                .onSuccess { replayedCount ->
                    if (replayedCount > 0) {
                        Timber.d("LitHubSyncWorker replayed %d pending offline actions", replayedCount)
                    }
                }.onFailure { error ->
                    Timber.w(error, "LitHubSyncWorker replayPendingActions failed (non-fatal)")
                }
        }.onFailure { error ->
            Timber.w(error, "LitHubSyncWorker replayPendingActions threw (non-fatal)")
        }

        if (!preferences.getBackgroundSyncEnabled()) {
            return Result.success()
        }

        val syncResult = repository.syncNotificationsForBackground()
        if (syncResult.isFailure) {
            Timber.w(syncResult.exceptionOrNull(), "LitHubSyncWorker failed (attempt=%d)", runAttemptCount)
            return if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
        }

        val nowMs = System.currentTimeMillis()
        val lastNotifiedMs = preferences.getLastNotifiedTimestampMs()
        val intervalMinutes = preferences.getBackgroundSyncIntervalMinutes()
        val cutoffMs =
            if (lastNotifiedMs > 0L) {
                lastNotifiedMs
            } else {
                nowMs - TimeUnit.MINUTES.toMillis(intervalMinutes.toLong())
            }

        val unreadItems = syncResult.getOrDefault(emptyList())
        val newHighPriorityItems =
            unreadItems.filter { item ->
                val itemTimestampMs =
                    item.updatedAtEpochMs
                        ?: estimateNotificationTimestampMs(item.updatedAtRelative, nowMs)
                item.isUnread &&
                    !item.isDone &&
                    isHighPriorityReason(item.reason) &&
                    itemTimestampMs > cutoffMs
            }

        if (newHighPriorityItems.isNotEmpty()) {
            postGroupedInboxNotifications(newHighPriorityItems)
        }

        preferences.setLastNotifiedTimestampMs(nowMs)
        LitHubWidgetUpdater.updateAll(applicationContext)
        return Result.success()
    }

    private fun postGroupedInboxNotifications(items: List<NotificationItem>) {
        val notificationManager =
            applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (!canPostNotifications(notificationManager)) return
        ensureInboxAlertChannel(notificationManager)

        val visibleItems = items.take(MAX_INDIVIDUAL_NOTIFICATIONS)
        visibleItems.forEach { item ->
            val notificationId =
                NOTIFICATION_ID_BASE +
                    ((item.id.hashCode() and 0x7FFFFFFF) % NOTIFICATION_ID_RANGE)
            val contentIntent =
                buildPendingIntent(
                    requestCode = notificationId,
                    deepLinkUri = deepLinkUriFor(item),
                )
            val notification =
                NotificationCompat
                    .Builder(applicationContext, CHANNEL_ID_INBOX_ALERTS)
                    .setSmallIcon(R.drawable.ic_launcher_monochrome)
                    .setContentTitle(item.title)
                    .setContentText("${item.repoFullName} · ${reasonLabel(item.reason)}")
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setGroup(GROUP_KEY_INBOX_ALERTS)
                    .setContentIntent(contentIntent)
                    .build()

            notificationManager.notify(notificationId, notification)
        }

        if (items.size > 1) {
            val inboxStyle =
                NotificationCompat
                    .InboxStyle()
                    .setBigContentTitle("${items.size} new GitHub alerts")
            visibleItems.forEach { item ->
                inboxStyle.addLine("${item.repoFullName}: ${item.title}")
            }
            if (items.size > visibleItems.size) {
                inboxStyle.setSummaryText("+${items.size - visibleItems.size} more in Inbox")
            }

            val summaryIntent =
                buildPendingIntent(
                    requestCode = SUMMARY_NOTIFICATION_ID,
                    deepLinkUri = INBOX_DEEP_LINK_URI,
                )
            val summaryNotification =
                NotificationCompat
                    .Builder(applicationContext, CHANNEL_ID_INBOX_ALERTS)
                    .setSmallIcon(R.drawable.ic_launcher_monochrome)
                    .setContentTitle("${items.size} new GitHub alerts")
                    .setContentText(visibleItems.first().title)
                    .setStyle(inboxStyle)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setGroup(GROUP_KEY_INBOX_ALERTS)
                    .setGroupSummary(true)
                    .setContentIntent(summaryIntent)
                    .build()

            notificationManager.notify(SUMMARY_NOTIFICATION_ID, summaryNotification)
        }
    }

    private fun canPostNotifications(notificationManager: NotificationManager): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted =
                ContextCompat.checkSelfPermission(
                    applicationContext,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return notificationManager.areNotificationsEnabled()
    }

    private fun ensureInboxAlertChannel(notificationManager: NotificationManager) {
        if (notificationManager.getNotificationChannel(CHANNEL_ID_INBOX_ALERTS) != null) return
        val channel =
            NotificationChannel(
                CHANNEL_ID_INBOX_ALERTS,
                CHANNEL_NAME_INBOX_ALERTS,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = CHANNEL_DESCRIPTION_INBOX_ALERTS
            }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildPendingIntent(requestCode: Int, deepLinkUri: String): PendingIntent {
        val intent =
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse(deepLinkUri),
                applicationContext,
                MainActivity::class.java,
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        return PendingIntent.getActivity(
            applicationContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID_INBOX_ALERTS = "lithub_inbox_alerts"
        private const val CHANNEL_NAME_INBOX_ALERTS = "Inbox Alerts"
        private const val CHANNEL_DESCRIPTION_INBOX_ALERTS =
            "Mentions, review requests, assignments, and authored thread alerts"
        private const val GROUP_KEY_INBOX_ALERTS = "com.lithub.android.INBOX_ALERTS"
        private const val INBOX_DEEP_LINK_URI = "lithub://tab/inbox"
        private const val SUMMARY_NOTIFICATION_ID = 4100
        private const val NOTIFICATION_ID_BASE = 4101
        private const val NOTIFICATION_ID_RANGE = 899 // 4101..4999
        private const val MAX_INDIVIDUAL_NOTIFICATIONS = 5
        private const val MAX_RETRY_ATTEMPTS = 3

        private val HIGH_PRIORITY_REASONS =
            setOf(
                NotificationReason.MENTION,
                NotificationReason.TEAM_MENTION,
                NotificationReason.REVIEW_REQUESTED,
                NotificationReason.ASSIGN,
                NotificationReason.SECURITY_ALERT,
                NotificationReason.APPROVAL_REQUESTED,
            )

        internal fun isHighPriorityReason(reason: NotificationReason): Boolean = reason in HIGH_PRIORITY_REASONS

        internal fun deepLinkUriFor(item: NotificationItem): String {
            val number = item.subjectNumber
            return when (item.subjectType) {
                "PullRequest" ->
                    if (number != null && number > 0) {
                        "https://github.com/${item.repoFullName}/pull/$number"
                    } else {
                        INBOX_DEEP_LINK_URI
                    }
                "Issue" ->
                    if (number != null && number > 0) {
                        "https://github.com/${item.repoFullName}/issues/$number"
                    } else {
                        INBOX_DEEP_LINK_URI
                    }
                "Release" -> "https://github.com/${item.repoFullName}/releases"
                "CheckSuite", "WorkflowRun" -> "https://github.com/${item.repoFullName}/actions"
                else -> INBOX_DEEP_LINK_URI
            }
        }

        internal fun estimateNotificationTimestampMs(updatedAtRelative: String, nowMs: Long): Long {
            val normalized = updatedAtRelative.trim().lowercase()
            if (normalized.isEmpty()) return nowMs
            if (normalized == "just now") return nowMs

            val token = normalized.removeSuffix(" ago").trim()
            val offsetMs =
                when {
                    token.endsWith("mo") ->
                        token
                            .removeSuffix("mo")
                            .toLongOrNull()
                            ?.let { TimeUnit.DAYS.toMillis(it * 30L) }
                    token.endsWith("d") ->
                        token
                            .removeSuffix("d")
                            .toLongOrNull()
                            ?.let { TimeUnit.DAYS.toMillis(it) }
                    token.endsWith("h") ->
                        token
                            .removeSuffix("h")
                            .toLongOrNull()
                            ?.let { TimeUnit.HOURS.toMillis(it) }
                    token.endsWith("m") ->
                        token
                            .removeSuffix("m")
                            .toLongOrNull()
                            ?.let { TimeUnit.MINUTES.toMillis(it) }
                    else -> null
                } ?: return nowMs

            return (nowMs - offsetMs).coerceAtLeast(0L)
        }

        internal fun reasonLabel(reason: NotificationReason): String = when (reason) {
            NotificationReason.REVIEW_REQUESTED -> "Review requested"
            NotificationReason.MENTION -> "Mentioned"
            NotificationReason.TEAM_MENTION -> "Team mentioned"
            NotificationReason.ASSIGN -> "Assigned"
            NotificationReason.APPROVAL_REQUESTED -> "Approval requested"
            NotificationReason.SECURITY_ALERT -> "Security alert"
            NotificationReason.COMMENT -> "Comment"
            NotificationReason.AUTHOR -> "Authored"
            NotificationReason.SUBSCRIBED -> "Subscribed"
            NotificationReason.CI_ACTIVITY -> "CI activity"
            NotificationReason.STATE_CHANGE -> "State changed"
            NotificationReason.MANUAL -> "Manual"
            NotificationReason.INVITATION -> "Invitation"
            NotificationReason.OTHER -> "Other"
        }
    }
}
