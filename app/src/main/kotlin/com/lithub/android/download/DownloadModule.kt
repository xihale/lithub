package com.lithub.android.download

import com.lithub.android.core.data.download.FileDownloadController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DownloadModule {
    @Binds
    @Singleton
    abstract fun bindFileDownloadController(
        impl: AndroidFileDownloadController,
    ): FileDownloadController
}
