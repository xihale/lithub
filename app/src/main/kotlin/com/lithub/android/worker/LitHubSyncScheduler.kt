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
class LitHubSyncScheduler internal constructor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val workManagerProvider: (Context) -> WorkManager = { WorkManager.getInstance(it) },
) : OfflineSyncTrigger {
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

    fun schedulePeriodicSync(
        intervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
        replaceExisting: Boolean = false,
    ) {
        enqueueWorkOperation("schedule periodic sync") { workManager ->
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
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_SYNC_WORK_NAME,
                policy,
                request,
            )
        }
    }

    fun cancelPeriodicSync() {
        enqueueWorkOperation("cancel periodic sync") { workManager ->
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_SYNC_WORK_NAME)
        }
    }

    override fun triggerImmediateSync() {
        enqueueWorkOperation("trigger immediate sync") { workManager ->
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

            workManager.enqueueUniqueWork(
                UNIQUE_IMMEDIATE_SYNC_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request,
            )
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
        const val UNIQUE_PERIODIC_SYNC_WORK_NAME = "lithub_periodic_sync"
        const val UNIQUE_IMMEDIATE_SYNC_WORK_NAME = "lithub_immediate_sync"
        const val SYNC_WORK_TAG = "lithub_sync"
        const val DEFAULT_INTERVAL_MINUTES = 30
        const val MIN_INTERVAL_MINUTES = 15L
        private const val BACKOFF_DELAY_MINUTES = 15L
    }
}
