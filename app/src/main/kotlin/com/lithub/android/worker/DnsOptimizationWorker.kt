package com.lithub.android.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.network.DohGitHubDns
import com.lithub.android.core.network.GitHubIpOptimizer
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import timber.log.Timber

@HiltWorker
class DnsOptimizationWorker
    @AssistedInject
    constructor(
        @Assisted appContext: Context,
        @Assisted workerParams: WorkerParameters,
        private val optimizer: GitHubIpOptimizer,
        private val dohGitHubDns: DohGitHubDns,
        private val preferences: UserPreferencesDataStore,
    ) : CoroutineWorker(appContext, workerParams) {
        override suspend fun doWork(): Result {
            if (!preferences.isDohEnabled) {
                return Result.success()
            }
            return runCatching {
                val dnsOnly = preferences.getDnsOnlyMode()
                val snapshot = optimizer.refreshAndOptimize(dnsOnlyMode = dnsOnly)
                preferences.setDnsOptimizationSnapshotJson(dohGitHubDns.exportSnapshotJson(snapshot))
                Timber.d(
                    "DnsOptimizationWorker refreshed %d hosts (fastly=%s %sms, core=%s %sms, dnsOnly=%s)",
                    snapshot.hosts.size,
                    snapshot.fastlyBestIp,
                    snapshot.fastlyBestRttMs,
                    snapshot.coreBestIp,
                    snapshot.coreBestRttMs,
                    snapshot.dnsOnlyMode,
                )
                Result.success()
            }.getOrElse { error ->
                Timber.w(error, "DnsOptimizationWorker failed")
                Result.retry()
            }
        }
    }
