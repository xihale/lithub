package com.lithub.android.core.network.di

import android.content.Context
import android.content.pm.ApplicationInfo
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.core.network.DohGitHubDns
import com.lithub.android.core.network.DynamicBaseUrlInterceptor
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubAuthInterceptor
import com.lithub.android.core.network.GitHubOAuthApi
import com.lithub.android.core.network.GitHubOAuthRetrofit
import com.lithub.android.core.network.GitHubTokenAuthenticator
import com.lithub.android.core.network.HttpCacheController
import com.lithub.android.core.network.HttpCachePolicyInterceptor
import com.lithub.android.core.network.NetworkAccelerationController
import com.lithub.android.core.network.NetworkAccelerationEventListenerFactory
import com.lithub.android.core.network.OAuthClientIdProvider
import com.lithub.android.core.network.SniDisguiseSocketFactory
import com.lithub.android.core.network.SniFallbackInterceptor
import dagger.BindsOptionalOf
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import javax.net.ssl.X509TrustManager

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    private const val GITHUB_API_BASE_URL = "https://api.github.com/"
    private const val GITHUB_OAUTH_BASE_URL = "https://github.com/"
    private const val HTTP_CACHE_SIZE_BYTES = 25L * 1024L * 1024L
    private const val MAX_REQUESTS = 64
    private const val MAX_REQUESTS_PER_HOST = 20
    private const val CONNECTION_POOL_MAX_IDLE = 16
    private const val CONNECTION_POOL_KEEP_ALIVE_MINUTES = 10L
    private const val PING_INTERVAL_SECONDS = 30L
    internal const val OAUTH_CALL_TIMEOUT_SECONDS = 10L

    @Provides
    @Singleton
    fun provideJson(): Json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }

    @Provides
    @Singleton
    fun provideHttpCache(
        @ApplicationContext context: Context,
    ): Cache = Cache(File(context.cacheDir, "http_cache"), HTTP_CACHE_SIZE_BYTES)

    @Provides
    @Singleton
    fun provideHttpCacheController(httpCache: Lazy<Cache>): HttpCacheController =
        HttpCacheController(cacheProvider = { httpCache.get() })

    @Provides
    @Singleton
    fun provideConnectionPool(): ConnectionPool =
        ConnectionPool(CONNECTION_POOL_MAX_IDLE, CONNECTION_POOL_KEEP_ALIVE_MINUTES, TimeUnit.MINUTES)

    @Provides
    @Singleton
    fun provideDohGitHubDns(
        configProvider: NetworkAccelerationConfigProvider,
        json: Json,
    ): DohGitHubDns =
        DohGitHubDns(
            configProvider = configProvider,
            json = json,
        )

    @Provides
    @Singleton
    fun providePlatformTrustManager(): X509TrustManager = SniDisguiseSocketFactory.createPlatformTrustManager()

    @Provides
    @Singleton
    fun provideSniDisguiseSocketFactory(
        trustManager: X509TrustManager,
        accelerationConfigProvider: NetworkAccelerationConfigProvider,
    ): SniDisguiseSocketFactory =
        SniDisguiseSocketFactory(
            delegate = SniDisguiseSocketFactory.createPlatformSslSocketFactory(trustManager),
            configProvider = accelerationConfigProvider,
        )

    @Provides
    @Singleton
    fun provideSniFallbackInterceptor(sniSocketFactory: SniDisguiseSocketFactory): SniFallbackInterceptor =
        SniFallbackInterceptor(sniSocketFactory)

    @Provides
    @Singleton
    fun provideNetworkAccelerationController(
        dohGitHubDns: Lazy<DohGitHubDns>,
        connectionPool: Lazy<ConnectionPool>,
        sniSocketFactory: Lazy<SniDisguiseSocketFactory>,
        configProvider: NetworkAccelerationConfigProvider,
    ): NetworkAccelerationController =
        NetworkAccelerationController(
            dnsProvider = { dohGitHubDns.get() },
            connectionPoolProvider = { connectionPool.get() },
            clearSniFallbacks = { sniSocketFactory.get().clearFallbacks() },
            configProvider = configProvider,
        )

    @Provides
    @Singleton
    fun provideOkHttpClient(
        dynamicBaseUrlInterceptor: DynamicBaseUrlInterceptor,
        sniFallbackInterceptor: SniFallbackInterceptor,
        authInterceptor: GitHubAuthInterceptor,
        tokenAuthenticator: GitHubTokenAuthenticator,
        httpCache: Cache,
        httpCacheController: HttpCacheController,
        connectionPool: ConnectionPool,
        dohGitHubDns: DohGitHubDns,
        trustManager: X509TrustManager,
        sniSocketFactory: SniDisguiseSocketFactory,
        @ApplicationContext context: Context,
    ): OkHttpClient {
        val isDebug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val dispatcher =
            Dispatcher().apply {
                maxRequests = MAX_REQUESTS
                maxRequestsPerHost = MAX_REQUESTS_PER_HOST
            }
        return OkHttpClient
            .Builder()
            .cache(httpCache)
            .dispatcher(dispatcher)
            .connectionPool(connectionPool)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .pingInterval(PING_INTERVAL_SECONDS, TimeUnit.SECONDS)
            .dns(dohGitHubDns)
            .sslSocketFactory(sniSocketFactory, trustManager)
            .eventListenerFactory(NetworkAccelerationEventListenerFactory(dohGitHubDns))
            .addInterceptor(dynamicBaseUrlInterceptor)
            .addInterceptor(sniFallbackInterceptor)
            .addInterceptor(authInterceptor)
            .authenticator(tokenAuthenticator)
            .addInterceptor(HttpCachePolicyInterceptor(httpCacheController))
            .apply {
                if (isDebug) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply {
                            level = HttpLoggingInterceptor.Level.BASIC
                        },
                    )
                }
            }.connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit {
        val contentType = "application/json".toMediaType()
        return Retrofit
            .Builder()
            .baseUrl(GITHUB_API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    @GitHubOAuthRetrofit
    fun provideOAuthRetrofit(
        baseOkHttpClient: OkHttpClient,
        sniFallbackInterceptor: SniFallbackInterceptor,
        json: Json,
        @ApplicationContext context: Context,
    ): Retrofit {
        val isDebug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val acceptJsonInterceptor =
            Interceptor { chain ->
                val request =
                    chain
                        .request()
                        .newBuilder()
                        .header("Accept", "application/json")
                        .header("User-Agent", "LitHub-Android/1.0")
                        .build()
                chain.proceed(request)
            }
        val oauthDispatcher =
            Dispatcher().apply {
                maxRequests = 16
                maxRequestsPerHost = 8
            }
        val oauthClient =
            baseOkHttpClient
                .newBuilder()
                .cache(null)
                .authenticator(Authenticator.NONE)
                .dispatcher(oauthDispatcher)
                .callTimeout(OAUTH_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .apply {
                    interceptors().clear()
                    addInterceptor(acceptJsonInterceptor)
                    addInterceptor(sniFallbackInterceptor)
                    if (isDebug) {
                        addInterceptor(
                            HttpLoggingInterceptor().apply {
                                level = HttpLoggingInterceptor.Level.BASIC
                            },
                        )
                    }
                }.build()
        val contentType = "application/json".toMediaType()
        return Retrofit
            .Builder()
            .baseUrl(GITHUB_OAUTH_BASE_URL)
            .client(oauthClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideGitHubApiService(retrofit: Retrofit): GitHubApiService = retrofit.create(GitHubApiService::class.java)

    @Provides
    @Singleton
    fun provideGitHubOAuthApi(
        @GitHubOAuthRetrofit retrofit: Retrofit,
    ): GitHubOAuthApi = retrofit.create(GitHubOAuthApi::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class OAuthBindingModule {
    @BindsOptionalOf
    abstract fun bindOptionalOAuthClientIdProvider(): OAuthClientIdProvider

    @BindsOptionalOf
    abstract fun bindOptionalTokenRefresher(): TokenRefresher
}
