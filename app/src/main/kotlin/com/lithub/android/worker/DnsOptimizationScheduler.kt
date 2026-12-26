package com.lithub.android.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.lithub.android.core.model.DnsOptimizationSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DnsOptimizationScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        fun schedulePeriodicRefresh(
            intervalMinutes: Int = DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES,
            replaceExisting: Boolean = false,
        ) {
            val clampedMinutes =
                intervalMinutes
                    .coerceAtLeast(DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES)
                    .toLong()
            val constraints =
                Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build()

            val request =
                PeriodicWorkRequestBuilder<DnsOptimizationWorker>(
                    clampedMinutes,
                    TimeUnit.MINUTES,
                ).setConstraints(constraints)
                    .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL,
                        BACKOFF_DELAY_MINUTES,
                        TimeUnit.MINUTES,
                    ).addTag(WORK_TAG)
                    .build()

            val policy =
                if (replaceExisting) {
                    ExistingPeriodicWorkPolicy.UPDATE
                } else {
                    ExistingPeriodicWorkPolicy.KEEP
                }
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK_NAME,
                policy,
                request,
            )
        }

        fun cancelPeriodicRefresh() {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
        }

        companion object {
            const val UNIQUE_PERIODIC_WORK_NAME = "lithub_periodic_dns_optimization"
            const val WORK_TAG = "lithub_dns_optimization"
            private const val BACKOFF_DELAY_MINUTES = 30L
        }
    }
