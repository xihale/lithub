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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DnsOptimizationScheduler internal constructor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val workManagerProvider: (Context) -> WorkManager = { WorkManager.getInstance(it) },
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : this(
        context = context,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1)),
        workManagerProvider = { WorkManager.getInstance(it) },
    )

    internal constructor(
        context: Context,
        dispatcher: CoroutineDispatcher,
        workManagerProvider: (Context) -> WorkManager = { WorkManager.getInstance(it) },
    ) : this(
        context = context,
        scope = CoroutineScope(SupervisorJob() + dispatcher.limitedParallelism(1)),
        workManagerProvider = workManagerProvider,
    )

    fun schedulePeriodicRefresh(
        intervalMinutes: Int = DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES,
        replaceExisting: Boolean = false,
    ) {
        enqueueWorkOperation("schedule periodic DNS refresh") { workManager ->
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
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK_NAME,
                policy,
                request,
            )
        }
    }

    fun cancelPeriodicRefresh() {
        enqueueWorkOperation("cancel periodic DNS refresh") { workManager ->
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
        }
    }

    private fun enqueueWorkOperation(
        operationName: String,
        block: (WorkManager) -> Unit,
    ) {
        scope.launch {
            runCatching {
                block(workManagerProvider(context))
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Timber.w(error, "Failed to %s", operationName)
            }
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK_NAME = "lithub_periodic_dns_optimization"
        const val WORK_TAG = "lithub_dns_optimization"
        private const val BACKOFF_DELAY_MINUTES = 30L
    }
}
