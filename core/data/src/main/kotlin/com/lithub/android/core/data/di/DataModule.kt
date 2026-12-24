package com.lithub.android.core.data.di

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.DefaultAuthRepository
import com.lithub.android.core.data.DefaultLitHubRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.OfflineSyncTrigger
import com.lithub.android.core.data.cache.ImageCacheCleaner
import com.lithub.android.core.model.TokenRefresher
import dagger.Binds
import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds
    @Singleton
    abstract fun bindLitHubRepository(impl: DefaultLitHubRepository): LitHubRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: DefaultAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindTokenRefresher(impl: DefaultAuthRepository): TokenRefresher

    @BindsOptionalOf
    abstract fun bindOptionalImageCacheCleaner(): ImageCacheCleaner

    @BindsOptionalOf
    abstract fun bindOptionalOfflineSyncTrigger(): OfflineSyncTrigger
}
