package com.lithub.android.di

import android.content.Context
import coil3.SingletonImageLoader
import com.lithub.android.core.data.OfflineSyncTrigger
import com.lithub.android.core.data.cache.ImageCacheCleaner
import com.lithub.android.worker.LitHubSyncScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CoilImageCacheCleaner
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ImageCacheCleaner {
        override suspend fun clear() {
            withContext(Dispatchers.IO) {
                runCatching {
                    val imageLoader = SingletonImageLoader.get(context)
                    imageLoader.memoryCache?.clear()
                    imageLoader.diskCache?.clear()
                }.getOrElse { }
            }
        }

        override suspend fun currentSizeBytes(): Long =
            withContext(Dispatchers.IO) {
                runCatching {
                    SingletonImageLoader.get(context).diskCache?.size ?: 0L
                }.getOrDefault(0L)
            }
    }

@Module
@InstallIn(SingletonComponent::class)
abstract class AppCacheModule {
    @Binds
    @Singleton
    abstract fun bindImageCacheCleaner(impl: CoilImageCacheCleaner): ImageCacheCleaner

    @Binds
    @Singleton
    abstract fun bindOfflineSyncTrigger(impl: LitHubSyncScheduler): OfflineSyncTrigger
}
