package com.lithub.android

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.lithub.android.core.data.cache.RepositoryMemoryCache
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.DarkModeSvgDecoder
import com.lithub.android.security.AppLockManager
import com.lithub.android.worker.LitHubSyncScheduler
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class LitHubApplication : Application(), SingletonImageLoader.Factory, Configuration.Provider {

    @Inject
    lateinit var okHttpClient: Lazy<OkHttpClient>

    @Inject
    lateinit var workerFactory: Lazy<HiltWorkerFactory>

    @Inject
    lateinit var syncScheduler: Lazy<LitHubSyncScheduler>

    @Inject
    lateinit var userPreferencesDataStore: Lazy<UserPreferencesDataStore>

    @Inject
    lateinit var repositoryMemoryCache: Lazy<RepositoryMemoryCache>

    @Inject
    lateinit var appLockManager: AppLockManager

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory.get())
            .build()

    private val imageOkHttpClient: OkHttpClient by lazy {
        // Share the injected OkHttpClient's connection pool & dispatcher while stripping
        // GitHubAuthInterceptor and the API HTTP disk cache so Bearer tokens are never sent
        // to external image hosts and images are not double-cached on disk alongside Coil's cache.
        okHttpClient.get().newBuilder()
            .cache(null)
            .apply { interceptors().clear() }
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        appLockManager.attachToProcessLifecycle()
        // Overlap DataStore disk read with Activity/Compose startup on Dispatchers.IO (no Keystore IPC),
        // then defer WorkManager initialization & periodic sync scheduling well past cold-start
        // first frame so SQLite/SystemJobScheduler setup never contends with startup rendering.
        applicationScope.launch {
            val prefs = userPreferencesDataStore.get()
            prefs.preload()
            delay(POST_STARTUP_SYNC_DELAY_MS)
            val onboardingCompleted = runCatching { prefs.getOnboardingCompleted() }
                .getOrDefault(false)
            val enabled = runCatching { prefs.getBackgroundSyncEnabled() }
                .getOrDefault(true)
            val intervalMinutes = runCatching { prefs.getBackgroundSyncIntervalMinutes() }
                .getOrDefault(LitHubSyncScheduler.DEFAULT_INTERVAL_MINUTES)
            if (onboardingCompleted && enabled) {
                syncScheduler.get().schedulePeriodicSync(
                    intervalMinutes = intervalMinutes,
                    replaceExisting = false,
                )
            } else {
                syncScheduler.get().cancelPeriodicSync()
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        repositoryMemoryCache.get().trimMemory(level)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .crossfade(true)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, MEMORY_CACHE_PERCENT)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve(IMAGE_CACHE_DIR))
                    .maxSizeBytes(DISK_CACHE_MAX_BYTES)
                    .build()
            }
            .components {
                add(DarkModeSvgDecoder.Factory(scaleToDensity = true))
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { imageOkHttpClient },
                    ),
                )
            }
            .build()
    }

    private companion object {
        private const val MEMORY_CACHE_PERCENT = 0.15
        private const val DISK_CACHE_MAX_BYTES = 50L * 1024L * 1024L
        private const val IMAGE_CACHE_DIR = "image_cache"
        private const val POST_STARTUP_SYNC_DELAY_MS = 5_000L
    }
}
