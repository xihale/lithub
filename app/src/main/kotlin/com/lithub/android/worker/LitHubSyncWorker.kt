package com.lithub.android.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lithub.android.MainActivity
import com.lithub.android.R
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.TokenRefreshResult
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.core.model.resolveNotificationDestination
import com.lithub.android.widget.LitHubWidgetUpdater
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import timber.log.Timber
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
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
            preferences.awaitPreload()
            return executeSync(
                repository = repository,
                preferences = preferences,
                tokenRefresher = tokenRefresher,
                runAttemptCount = runAttemptCount,
                onPostNotifications = ::postGroupedInboxNotifications,
                onUpdateWidgets = { LitHubWidgetUpdater.updateAll(applicationContext) },
            )
        }

        private fun postGroupedInboxNotifications(items: List<NotificationItem>) {
            val notificationManager =
                applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (!canPostNotifications(notificationManager)) return
            ensureInboxAlertChannel(notificationManager)

            val activeWebBaseUrl = preferences.webBaseUrl
            val visibleItems = items.take(MAX_INDIVIDUAL_NOTIFICATIONS)
            visibleItems.forEach { item ->
                val notificationId =
                    NOTIFICATION_ID_BASE +
                        ((item.id.hashCode() and 0x7FFFFFFF) % NOTIFICATION_ID_RANGE)
                val contentIntent =
                    buildPendingIntent(
                        requestCode = notificationId,
                        deepLinkUri = deepLinkUriFor(item, webBaseUrl = activeWebBaseUrl),
                    )
                val reasonText = applicationContext.getString(reasonLabelRes(item.reason))
                val notification =
                    NotificationCompat
                        .Builder(applicationContext, CHANNEL_ID_INBOX_ALERTS)
                        .setSmallIcon(R.drawable.ic_launcher_monochrome)
                        .setContentTitle(item.title)
                        .setContentText("${item.repoFullName} · $reasonText")
                        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setAutoCancel(true)
                        .setOnlyAlertOnce(true)
                        .setGroup(GROUP_KEY_INBOX_ALERTS)
                        .setContentIntent(contentIntent)
                        .build()

                notificationManager.notify(notificationId, notification)
            }

            if (items.size > 1) {
                val summaryTitle =
                    applicationContext.resources.getQuantityString(
                        R.plurals.notification_inbox_summary_title,
                        items.size,
                        items.size,
                    )
                val inboxStyle =
                    NotificationCompat
                        .InboxStyle()
                        .setBigContentTitle(summaryTitle)
                visibleItems.forEach { item ->
                    inboxStyle.addLine("${item.repoFullName}: ${item.title}")
                }
                if (items.size > visibleItems.size) {
                    val remaining = items.size - visibleItems.size
                    inboxStyle.setSummaryText(
                        applicationContext.getString(R.string.notification_inbox_more_summary, remaining),
                    )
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
                        .setContentTitle(summaryTitle)
                        .setContentText(visibleItems.first().title)
                        .setStyle(inboxStyle)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setAutoCancel(true)
                        .setOnlyAlertOnce(true)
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
            val channel =
                NotificationChannel(
                    CHANNEL_ID_INBOX_ALERTS,
                    applicationContext.getString(R.string.notification_channel_inbox_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = applicationContext.getString(R.string.notification_channel_inbox_description)
                }
            notificationManager.createNotificationChannel(channel)
        }

        private fun buildPendingIntent(
            requestCode: Int,
            deepLinkUri: String,
        ): PendingIntent {
            val intent =
                Intent(
                    Intent.ACTION_VIEW,
                    deepLinkUri.toUri(),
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
            private const val GROUP_KEY_INBOX_ALERTS = "com.lithub.android.INBOX_ALERTS"
            private const val INBOX_DEEP_LINK_URI = "lithub://tab/inbox"
            private const val SUMMARY_NOTIFICATION_ID = 4100
            private const val NOTIFICATION_ID_BASE = 4101
            private const val NOTIFICATION_ID_RANGE = 899 // 4101..4999
            private const val MAX_INDIVIDUAL_NOTIFICATIONS = 5
            private const val MAX_RETRY_ATTEMPTS = 3

            internal suspend fun executeSync(
                repository: LitHubRepository,
                preferences: UserPreferencesStore,
                tokenRefresher: TokenRefresher,
                runAttemptCount: Int = 0,
                nowMs: Long = System.currentTimeMillis(),
                zoneId: ZoneId = ZoneId.systemDefault(),
                onPostNotifications: (List<NotificationItem>) -> Unit,
                onUpdateWidgets: suspend () -> Unit,
            ): Result {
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
                        .fold(
                            onSuccess = { replayedCount ->
                                if (replayedCount > 0) {
                                    Timber.d("LitHubSyncWorker replayed %d pending offline actions", replayedCount)
                                }
                            },
                            onFailure = { error ->
                                Timber.w(error, "LitHubSyncWorker replayPendingActions failed (non-fatal)")
                            },
                        )
                }.fold(
                    onSuccess = {},
                    onFailure = { error ->
                        Timber.w(error, "LitHubSyncWorker replayPendingActions threw (non-fatal)")
                    },
                )

                if (!preferences.getBackgroundSyncEnabled()) {
                    return Result.success()
                }

                val syncResult = repository.syncNotificationsForBackground()
                if (syncResult.isFailure) {
                    Timber.w(syncResult.exceptionOrNull(), "LitHubSyncWorker failed (attempt=%d)", runAttemptCount)
                    return if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
                }

                val lastNotifiedMs = preferences.getLastNotifiedTimestampMs()
                val lastSecurityNotifiedMs = preferences.getLastSecurityNotifiedTimestampMs()
                val intervalMinutes = preferences.getBackgroundSyncIntervalMinutes()
                val cutoffMs =
                    if (lastNotifiedMs > 0L) {
                        lastNotifiedMs
                    } else {
                        (nowMs - TimeUnit.MINUTES.toMillis(intervalMinutes.toLong())).coerceAtLeast(0L)
                    }
                val securityCutoffMs = maxOf(cutoffMs, lastSecurityNotifiedMs)

                val workingHours = preferences.getWorkingHoursConfig()
                val enabledReasons = preferences.getAlertReasons()
                val isWithinWorkingHours = workingHours.isWithinWorkingHours(nowMs, zoneId)

                val unreadItems = syncResult.getOrDefault(emptyList())
                val matchingItems =
                    unreadItems.filter { item ->
                        val itemTimestampMs =
                            item.updatedAtEpochMs
                                ?: estimateNotificationTimestampMs(item.updatedAtRelative, nowMs)
                        val effectiveCutoffMs =
                            if (item.reason == NotificationReason.SECURITY_ALERT) {
                                securityCutoffMs
                            } else {
                                cutoffMs
                            }
                        item.isUnread &&
                            !item.isDone &&
                            item.reason in enabledReasons &&
                            itemTimestampMs > effectiveCutoffMs
                    }

                if (isWithinWorkingHours) {
                    if (matchingItems.isNotEmpty()) {
                        onPostNotifications(matchingItems)
                    }
                    preferences.setLastNotifiedTimestampMs(nowMs)
                    preferences.setLastSecurityNotifiedTimestampMs(nowMs)
                } else {
                    var securityWatermarkUpdated = false
                    if (workingHours.securityAlertsBypassWorkingHours) {
                        val securityItems = matchingItems.filter { it.reason == NotificationReason.SECURITY_ALERT }
                        if (securityItems.isNotEmpty()) {
                            onPostNotifications(securityItems)
                            preferences.setLastSecurityNotifiedTimestampMs(nowMs)
                            securityWatermarkUpdated = true
                        }
                    }
                    if (workingHours.deferredDigestEnabled) {
                        // Hold lastNotifiedTimestampMs unchanged during off-hours so the next active
                        // window posts one grouped catch-up digest. Anchor to cutoffMs only on a fresh
                        // store (lastNotifiedMs == 0L) so off-hours items are not lost when hours resume.
                        if (lastNotifiedMs == 0L && cutoffMs > 0L) {
                            preferences.setLastNotifiedTimestampMs(cutoffMs)
                        }
                    } else {
                        preferences.setLastNotifiedTimestampMs(nowMs)
                        if (!securityWatermarkUpdated) {
                            preferences.setLastSecurityNotifiedTimestampMs(nowMs)
                        }
                    }
                }

                onUpdateWidgets()
                return Result.success()
            }

            internal fun deepLinkUriFor(
                item: NotificationItem,
                webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
            ): String =
                resolveNotificationDestination(item, webBaseUrl = webBaseUrl)
                    ?.toDeepLinkUri(webBaseUrl = webBaseUrl)
                    ?: INBOX_DEEP_LINK_URI

            internal fun estimateNotificationTimestampMs(
                updatedAtRelative: String,
                nowMs: Long,
            ): Long {
                val trimmed = updatedAtRelative.trim()
                if (trimmed.isEmpty()) return nowMs

                parseIsoTimestampMs(trimmed)?.let { return it }

                val normalized = trimmed.lowercase()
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

            private fun parseIsoTimestampMs(raw: String): Long? {
                if (raw.length < 10 || !raw[0].isDigit() || raw[4] != '-') return null
                return runCatching { Instant.parse(raw).toEpochMilli() }
                    .recoverCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
                    .getOrNull()
                    ?.coerceAtLeast(0L)
            }

            @StringRes
            internal fun reasonLabelRes(reason: NotificationReason): Int =
                when (reason) {
                    NotificationReason.REVIEW_REQUESTED -> R.string.notification_reason_review_requested
                    NotificationReason.MENTION -> R.string.notification_reason_mention
                    NotificationReason.TEAM_MENTION -> R.string.notification_reason_team_mention
                    NotificationReason.ASSIGN -> R.string.notification_reason_assign
                    NotificationReason.APPROVAL_REQUESTED -> R.string.notification_reason_approval_requested
                    NotificationReason.SECURITY_ALERT -> R.string.notification_reason_security_alert
                    NotificationReason.COMMENT -> R.string.notification_reason_comment
                    NotificationReason.AUTHOR -> R.string.notification_reason_author
                    NotificationReason.SUBSCRIBED -> R.string.notification_reason_subscribed
                    NotificationReason.CI_ACTIVITY -> R.string.notification_reason_ci_activity
                    NotificationReason.STATE_CHANGE -> R.string.notification_reason_state_change
                    NotificationReason.MANUAL -> R.string.notification_reason_manual
                    NotificationReason.INVITATION -> R.string.notification_reason_invitation
                    NotificationReason.OTHER -> R.string.notification_reason_other
                }
        }
    }
