package com.lithub.android.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.lithub.android.core.data.OfflineSyncTrigger
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LitHubSyncScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : OfflineSyncTrigger {
        fun schedulePeriodicSync(
            intervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
            replaceExisting: Boolean = false,
        ) {
            val clampedMinutes = intervalMinutes.toLong().coerceAtLeast(MIN_INTERVAL_MINUTES)
            val constraints =
                Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build()

            val request =
                PeriodicWorkRequestBuilder<LitHubSyncWorker>(
                    clampedMinutes,
                    TimeUnit.MINUTES,
                ).setConstraints(constraints)
                    .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL,
                        BACKOFF_DELAY_MINUTES,
                        TimeUnit.MINUTES,
                    ).addTag(SYNC_WORK_TAG)
                    .build()

            val policy =
                if (replaceExisting) {
                    ExistingPeriodicWorkPolicy.UPDATE
                } else {
                    ExistingPeriodicWorkPolicy.KEEP
                }
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_SYNC_WORK_NAME,
                policy,
                request,
            )
        }

        fun cancelPeriodicSync() {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_PERIODIC_SYNC_WORK_NAME)
        }

        override fun triggerImmediateSync() {
            val constraints =
                Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

            val request =
                OneTimeWorkRequestBuilder<LitHubSyncWorker>()
                    .setConstraints(constraints)
                    .addTag(SYNC_WORK_TAG)
                    .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_IMMEDIATE_SYNC_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request,
            )
        }

        companion object {
            const val UNIQUE_PERIODIC_SYNC_WORK_NAME = "lithub_periodic_sync"
            const val UNIQUE_IMMEDIATE_SYNC_WORK_NAME = "lithub_immediate_sync"
            const val SYNC_WORK_TAG = "lithub_sync"
            const val DEFAULT_INTERVAL_MINUTES = 30
            const val MIN_INTERVAL_MINUTES = 15L
            private const val BACKOFF_DELAY_MINUTES = 15L
        }
    }
