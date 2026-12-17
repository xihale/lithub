package com.lithub.android.core.database.di

import android.content.Context
import androidx.room.Room
import com.lithub.android.core.database.LitHubDatabase
import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.network.TokenProvider
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): LitHubDatabase =
        Room.databaseBuilder(
            context,
            LitHubDatabase::class.java,
            "lithub.db",
        ).fallbackToDestructiveMigration(dropAllTables = true).build()

    @Provides
    fun provideRepoDao(db: LitHubDatabase): RepoDao = db.repoDao()

    @Provides
    fun provideNotificationDao(db: LitHubDatabase): NotificationDao = db.notificationDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TokenProviderModule {
    @Binds
    @Singleton
    abstract fun bindTokenProvider(impl: UserPreferencesDataStore): TokenProvider
}
