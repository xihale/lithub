package com.lithub.android

import android.app.Application
import android.content.ComponentCallbacks2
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
import com.lithub.android.core.data.DefaultLitHubRepository
import com.lithub.android.core.data.cache.RepositoryMemoryCache
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.DarkModeSvgDecoder
import com.lithub.android.core.network.SniFallbackInterceptor
import com.lithub.android.security.AppLockManager
import com.lithub.android.worker.LitHubSyncScheduler
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import timber.log.Timber
import java.util.concurrent.TimeUnit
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

    @Inject
    lateinit var sniFallbackInterceptor: Lazy<SniFallbackInterceptor>

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var imageLoaderInitialized = false

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory.get())
            .build()

    private val imageOkHttpClient: OkHttpClient by lazy {
        // Strip GitHubAuthInterceptor and the API HTTP disk cache so Bearer tokens are never sent
        // to external image hosts and images are not double-cached on disk alongside Coil's cache.
        // Use a dedicated connection pool & dispatcher so image traffic cannot starve API calls.
        okHttpClient.get().newBuilder()
            .cache(null)
            .connectionPool(ConnectionPool(IMAGE_POOL_MAX_IDLE_CONNECTIONS, IMAGE_POOL_KEEP_ALIVE_MINUTES, TimeUnit.MINUTES))
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = IMAGE_MAX_REQUESTS
                    maxRequestsPerHost = IMAGE_MAX_REQUESTS_PER_HOST
                },
            )
            .apply {
                interceptors().clear()
                addInterceptor(sniFallbackInterceptor.get())
                addInterceptor(AvatarSizeInterceptor())
            }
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
            // Prewarm the token cache asynchronously so cold-start request bursts hit the
            // interceptor's non-blocking cached-token fast path instead of tokenMutex.
            launch { runCatching { prefs.getAccessToken() } }
            // Warm DNS/TCP/TLS (including HTTP/2) for the hottest GitHub hosts in the background.
            launch {
                PRECONNECT_HOSTS.forEach { url ->
                    launch { runCatching { preconnect(url) } }
                }
            }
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

    private fun preconnect(url: String) {
        val request = Request.Builder()
            .url(url)
            .head()
            .build()
        // Avatars load through imageOkHttpClient's own pool, so warm that client's connection.
        val client = if (request.url.host == AVATAR_HOST) imageOkHttpClient else okHttpClient.get()
        val call = client.newCall(request)
        call.timeout().timeout(PRECONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        call.execute().close()
    }

    private class AvatarSizeInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val url = request.url
            if (request.method == "GET" &&
                url.host == AVATAR_HOST &&
                url.encodedPath.startsWith("/u/") &&
                url.queryParameter("s") == null &&
                url.queryParameter("size") == null
            ) {
                val resizedUrl = url.newBuilder().addQueryParameter("s", AVATAR_DEFAULT_SIZE).build()
                return chain.proceed(request.newBuilder().url(resizedUrl).build())
            }
            return chain.proceed(request)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        repositoryMemoryCache.get().trimMemory(level)
        // Only trim the singleton repository if it has already been instantiated; never force
        // eager construction from a lifecycle callback.
        DefaultLitHubRepository.trimMemoryIfInitialized(level)
        if (imageLoaderInitialized) {
            runCatching {
                val memoryCache = SingletonImageLoader.get(this).memoryCache
                when {
                    level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                        level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                        memoryCache?.clear()
                    }
                    level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> {
                        memoryCache?.let { cache -> cache.trimToSize(cache.size / 2) }
                    }
                }
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .crossfade(true)
            .memoryCache {
                val cacheBytes = (Runtime.getRuntime().maxMemory() * MEMORY_CACHE_PERCENT)
                    .toLong()
                    .coerceAtMost(MEMORY_CACHE_MAX_BYTES)
                MemoryCache.Builder()
                    .maxSizeBytes(cacheBytes)
                    .weakReferencesEnabled(false)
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
            .also { imageLoaderInitialized = true }
    }

    private companion object {
        private const val MEMORY_CACHE_PERCENT = 0.15
        private const val MEMORY_CACHE_MAX_BYTES = 16L * 1024L * 1024L
        private const val DISK_CACHE_MAX_BYTES = 50L * 1024L * 1024L
        private const val IMAGE_CACHE_DIR = "image_cache"
        private const val IMAGE_POOL_MAX_IDLE_CONNECTIONS = 5
        private const val IMAGE_POOL_KEEP_ALIVE_MINUTES = 5L
        private const val IMAGE_MAX_REQUESTS = 32
        private const val IMAGE_MAX_REQUESTS_PER_HOST = 8
        private const val POST_STARTUP_SYNC_DELAY_MS = 5_000L
        private const val PRECONNECT_TIMEOUT_SECONDS = 5L
        private const val AVATAR_HOST = "avatars.githubusercontent.com"
        private const val AVATAR_DEFAULT_SIZE = "160"
        private val PRECONNECT_HOSTS = listOf(
            "https://api.github.com/",
            "https://raw.githubusercontent.com/",
            "https://avatars.githubusercontent.com/u/0?s=16",
        )
    }
}
