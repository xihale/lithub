package com.lithub.android

import android.app.Activity
import android.app.Application
import android.os.Bundle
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
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.core.network.DohGitHubDns
import com.lithub.android.core.network.SniFallbackInterceptor
import com.lithub.android.security.AppLockManager
import com.lithub.android.worker.DnsOptimizationScheduler
import com.lithub.android.worker.LitHubSyncScheduler
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import timber.log.Timber
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@HiltAndroidApp
class LitHubApplication :
    Application(),
    SingletonImageLoader.Factory,
    Configuration.Provider {
    @Inject
    lateinit var okHttpClient: Lazy<OkHttpClient>

    @Inject
    lateinit var workerFactory: Lazy<HiltWorkerFactory>

    @Inject
    lateinit var syncScheduler: Lazy<LitHubSyncScheduler>

    @Inject
    lateinit var dnsOptimizationScheduler: Lazy<DnsOptimizationScheduler>

    @Inject
    lateinit var dohGitHubDns: Lazy<DohGitHubDns>

    @Inject
    lateinit var userPreferencesDataStore: Lazy<UserPreferencesDataStore>

    @Inject
    lateinit var repositoryMemoryCache: Lazy<RepositoryMemoryCache>

    @Inject
    lateinit var appLockManager: AppLockManager

    @Inject
    lateinit var sniFallbackInterceptor: Lazy<SniFallbackInterceptor>

    @Inject
    lateinit var tokenRefresher: Lazy<TokenRefresher>

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var imageLoaderInitialized = false

    private val startedActivityCount = AtomicInteger(0)

    @Volatile
    private var backgroundedAtMs = 0L
    private val lastPreconnectMs = AtomicLong(0L)

    override val workManagerConfiguration: Configuration
        get() =
            Configuration
                .Builder()
                .setWorkerFactory(workerFactory.get())
                .build()

    private val imageOkHttpClient: OkHttpClient by lazy {
        // Strip GitHubAuthInterceptor and the API HTTP disk cache so Bearer tokens are never sent
        // to external image hosts and images are not double-cached on disk alongside Coil's cache.
        // Use a dedicated connection pool & dispatcher so image traffic cannot starve API calls.
        okHttpClient
            .get()
            .newBuilder()
            .cache(null)
            .authenticator(okhttp3.Authenticator.NONE)
            .connectionPool(
                ConnectionPool(IMAGE_POOL_MAX_IDLE_CONNECTIONS, IMAGE_POOL_KEEP_ALIVE_MINUTES, TimeUnit.MINUTES),
            ).dispatcher(
                Dispatcher().apply {
                    maxRequests = IMAGE_MAX_REQUESTS
                    maxRequestsPerHost = IMAGE_MAX_REQUESTS_PER_HOST
                },
            ).apply {
                interceptors().clear()
                addInterceptor(sniFallbackInterceptor.get())
                addInterceptor(AvatarSizeInterceptor())
            }.build()
    }

    private val imageCallFactory: Call.Factory by lazy {
        InFlightImageCoalescerCallFactory(
            delegate = imageOkHttpClient,
            followerTimeoutMs = imageOkHttpClient.readTimeoutMillis.toLong(),
        )
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        appLockManager.attachToProcessLifecycle()
        registerForegroundPreconnectCallbacks()
        // Overlap DataStore disk read with Activity/Compose startup on Dispatchers.IO (no Keystore IPC),
        // then defer WorkManager initialization & periodic sync scheduling well past cold-start
        // first frame so SQLite/SystemJobScheduler setup never contends with startup rendering.
        applicationScope.launch {
            val prefs = userPreferencesDataStore.get()
            prefs.preload()
            // Seed ranked preferred GitHub/Fastly IPs before cold-start preconnect runs.
            runCatching {
                val persistedDns = prefs.getDnsOptimizationSnapshotJson()
                val dns = dohGitHubDns.get()
                dns.updateMetadata(
                    dnsOnlyMode = prefs.getDnsOnlyMode(),
                    autoRefreshEnabled = prefs.getDnsAutoRefreshEnabled(),
                    autoRefreshIntervalMinutes = prefs.getDnsAutoRefreshIntervalMinutes(),
                )
                if (!persistedDns.isNullOrBlank()) {
                    dns.seedFromPersisted(persistedDns)
                }
            }.getOrElse { }
            // Prewarm the token cache asynchronously so cold-start request bursts hit the
            // interceptor's non-blocking cached-token fast path instead of tokenMutex.
            launch { runCatching { prefs.getAccessToken() }.fold(onSuccess = {}, onFailure = {}) }
            // Warm DNS/TCP/TLS (including HTTP/2) for the hottest GitHub hosts in the background.
            launch {
                lastPreconnectMs.set(System.currentTimeMillis())
                PRECONNECT_HOSTS.forEach { url ->
                    launch { runCatching { preconnect(url) }.getOrElse { } }
                }
            }
            delay(POST_STARTUP_SYNC_DELAY_MS)
            val isSignedIn =
                runCatching {
                    prefs.getFastSessionSnapshot().hasStoredCredentials ||
                        !prefs.getAccessToken().isNullOrBlank()
                }.getOrDefault(false)
            val enabled =
                runCatching { prefs.getBackgroundSyncEnabled() }
                    .getOrDefault(true)
            val intervalMinutes =
                runCatching { prefs.getBackgroundSyncIntervalMinutes() }
                    .getOrDefault(LitHubSyncScheduler.DEFAULT_INTERVAL_MINUTES)
            runCatching {
                if (isSignedIn && enabled) {
                    syncScheduler.get().schedulePeriodicSync(
                        intervalMinutes = intervalMinutes,
                        replaceExisting = false,
                    )
                } else {
                    syncScheduler.get().cancelPeriodicSync()
                }
            }.getOrElse { }
            val dnsAutoEnabled = runCatching { prefs.getDnsAutoRefreshEnabled() }.getOrDefault(true)
            val dnsAutoInterval =
                runCatching { prefs.getDnsAutoRefreshIntervalMinutes() }
                    .getOrDefault(
                        com.lithub.android.core.model.DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES,
                    )
            if (prefs.isDohEnabled && dnsAutoEnabled) {
                dnsOptimizationScheduler.get().schedulePeriodicRefresh(
                    intervalMinutes = dnsAutoInterval,
                    replaceExisting = false,
                )
            } else {
                dnsOptimizationScheduler.get().cancelPeriodicRefresh()
            }
        }
    }

    private fun registerForegroundPreconnectCallbacks() {
        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityStarted(activity: Activity) {
                    if (startedActivityCount.incrementAndGet() == 1) {
                        val backgroundedAt = backgroundedAtMs
                        if (backgroundedAt != 0L &&
                            System.currentTimeMillis() - backgroundedAt >= FOREGROUND_PRECONNECT_MIN_BACKGROUND_MS
                        ) {
                            backgroundedAtMs = 0L
                            preconnectCriticalHostsIfStale()
                            applicationScope.launch {
                                runCatching { tokenRefresher.get().refreshIfExpiringSoon() }
                                    .fold(onSuccess = {}, onFailure = {})
                            }
                        }
                    }
                }

                override fun onActivityStopped(activity: Activity) {
                    if (startedActivityCount.decrementAndGet() == 0) {
                        backgroundedAtMs = System.currentTimeMillis()
                    }
                }

                override fun onActivityCreated(
                    activity: Activity,
                    savedInstanceState: Bundle?,
                ) = Unit

                override fun onActivityResumed(activity: Activity) = Unit

                override fun onActivityPaused(activity: Activity) = Unit

                override fun onActivitySaveInstanceState(
                    activity: Activity,
                    outState: Bundle,
                ) = Unit

                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
    }

    /**
     * Re-warms critical GitHub H2 sockets if at least [minIntervalMs] have elapsed since the last
     * preconnect burst. Safe to call from lifecycle callbacks; failures are ignored.
     */
    fun preconnectCriticalHostsIfStale(minIntervalMs: Long = 30_000L) {
        val now = System.currentTimeMillis()
        while (true) {
            val last = lastPreconnectMs.get()
            if (now - last < minIntervalMs) return
            if (lastPreconnectMs.compareAndSet(last, now)) break
        }
        applicationScope.launch {
            PRECONNECT_HOSTS.forEach { url ->
                launch { runCatching { preconnect(url) }.getOrElse { } }
            }
        }
    }

    private fun preconnect(url: String) {
        val request =
            Request
                .Builder()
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
        override fun intercept(chain: Interceptor.Chain): Response =
            chain.proceed(InFlightImageCoalescerCallFactory.normalizeAvatarRequest(chain.request()))
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        trimMemoryCaches(level)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        trimMemoryCaches(RepositoryMemoryCache.TRIM_MEMORY_COMPLETE)
    }

    private fun trimMemoryCaches(level: Int) {
        repositoryMemoryCache.get().trimMemory(level)
        // Only trim the singleton repository if it has already been instantiated; never force
        // eager construction from a lifecycle callback.
        DefaultLitHubRepository.trimMemoryIfInitialized(level)
        if (imageLoaderInitialized) {
            runCatching {
                val memoryCache = SingletonImageLoader.get(this).memoryCache
                when {
                    level >= RepositoryMemoryCache.TRIM_MEMORY_UI_HIDDEN ||
                        level >= RepositoryMemoryCache.TRIM_MEMORY_BACKGROUND ||
                        level == RepositoryMemoryCache.TRIM_MEMORY_RUNNING_CRITICAL -> {
                        memoryCache?.clear()
                    }
                    level >= RepositoryMemoryCache.TRIM_MEMORY_RUNNING_MODERATE -> {
                        memoryCache?.let { cache -> cache.trimToSize(cache.size / 2) }
                    }
                }
            }.getOrElse { }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .crossfade(true)
            .memoryCache {
                val cacheBytes =
                    (Runtime.getRuntime().maxMemory() * MEMORY_CACHE_PERCENT)
                        .toLong()
                        .coerceAtMost(MEMORY_CACHE_MAX_BYTES)
                MemoryCache
                    .Builder()
                    .maxSizeBytes(cacheBytes)
                    .weakReferencesEnabled(false)
                    .build()
            }.diskCache {
                DiskCache
                    .Builder()
                    .directory(context.cacheDir.resolve(IMAGE_CACHE_DIR))
                    .maxSizeBytes(DISK_CACHE_MAX_BYTES)
                    .build()
            }.components {
                add(DarkModeSvgDecoder.Factory(scaleToDensity = true))
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { imageCallFactory },
                    ),
                )
            }.build()
            .also { imageLoaderInitialized = true }

    internal companion object {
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
        internal const val MAX_SHARED_IMAGE_BYTES = InFlightImageCoalescerCallFactory.MAX_SHARED_IMAGE_BYTES
        private const val FOREGROUND_PRECONNECT_MIN_BACKGROUND_MS = 30_000L
        private val PRECONNECT_HOSTS =
            listOf(
                "https://api.github.com/",
                "https://raw.githubusercontent.com/",
                "https://avatars.githubusercontent.com/u/0?s=16",
            )
    }
}
