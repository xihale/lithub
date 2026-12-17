package com.lithub.android.core.network.di

import android.content.Context
import android.content.pm.ApplicationInfo
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubAuthInterceptor
import com.lithub.android.core.network.GitHubOAuthApi
import com.lithub.android.core.network.GitHubOAuthRetrofit
import com.lithub.android.core.network.OAuthClientIdProvider
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val GITHUB_API_BASE_URL = "https://api.github.com/"
    private const val GITHUB_OAUTH_BASE_URL = "https://github.com/"

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        authInterceptor: GitHubAuthInterceptor,
        @ApplicationContext context: Context,
    ): OkHttpClient {
        val isDebug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .apply {
                if (isDebug) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply {
                            level = HttpLoggingInterceptor.Level.BASIC
                        },
                    )
                }
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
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
        json: Json,
        @ApplicationContext context: Context,
    ): Retrofit {
        val isDebug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val acceptJsonInterceptor = Interceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Accept", "application/json")
                .header("User-Agent", "LitHub-Android/1.0")
                .build()
            chain.proceed(request)
        }
        val oauthClient = baseOkHttpClient.newBuilder()
            .apply {
                interceptors().clear()
                addInterceptor(acceptJsonInterceptor)
                if (isDebug) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply {
                            level = HttpLoggingInterceptor.Level.BASIC
                        },
                    )
                }
            }
            .build()
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(GITHUB_OAUTH_BASE_URL)
            .client(oauthClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideGitHubApiService(retrofit: Retrofit): GitHubApiService =
        retrofit.create(GitHubApiService::class.java)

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
}
