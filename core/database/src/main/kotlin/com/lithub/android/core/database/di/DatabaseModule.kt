package com.lithub.android.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.lithub.android.core.database.DatabaseCleaner
import com.lithub.android.core.database.DownloadDao
import com.lithub.android.core.database.HomeCacheDao
import com.lithub.android.core.database.LitHubDatabase
import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.OfflinePendingActionDao
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.SavedInboxFilterDao
import com.lithub.android.core.database.SavedReplyDao
import com.lithub.android.core.database.SavedSearchDao
import com.lithub.android.core.database.SearchHistoryDao
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import com.lithub.android.core.model.TokenProvider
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
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): LitHubDatabase =
        Room
            .databaseBuilder(
                context,
                LitHubDatabase::class.java,
                "lithub.db",
            ).addMigrations(
                LitHubDatabase.MIGRATION_1_2,
                LitHubDatabase.MIGRATION_2_3,
                LitHubDatabase.MIGRATION_3_4,
                LitHubDatabase.MIGRATION_4_5,
                LitHubDatabase.MIGRATION_5_6,
                LitHubDatabase.MIGRATION_6_7,
                LitHubDatabase.MIGRATION_7_8,
                LitHubDatabase.MIGRATION_8_9,
                LitHubDatabase.MIGRATION_9_10,
                LitHubDatabase.MIGRATION_10_11,
                LitHubDatabase.MIGRATION_11_12,
                LitHubDatabase.MIGRATION_12_13,
                LitHubDatabase.MIGRATION_13_14,
            ).setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideRepoDao(db: LitHubDatabase): RepoDao = db.repoDao()

    @Provides
    fun provideNotificationDao(db: LitHubDatabase): NotificationDao = db.notificationDao()

    @Provides
    fun provideHomeCacheDao(db: LitHubDatabase): HomeCacheDao = db.homeCacheDao()

    @Provides
    fun provideSearchHistoryDao(db: LitHubDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    fun provideSavedReplyDao(db: LitHubDatabase): SavedReplyDao = db.savedReplyDao()

    @Provides
    fun provideSavedInboxFilterDao(db: LitHubDatabase): SavedInboxFilterDao = db.savedInboxFilterDao()

    @Provides
    fun provideSavedSearchDao(db: LitHubDatabase): SavedSearchDao = db.savedSearchDao()

    @Provides
    fun provideOfflinePendingActionDao(db: LitHubDatabase): OfflinePendingActionDao = db.offlinePendingActionDao()

    @Provides
    fun provideDownloadDao(db: LitHubDatabase): DownloadDao = db.downloadDao()

    @Provides
    @Singleton
    fun provideDatabaseCleaner(db: LitHubDatabase): DatabaseCleaner = db
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TokenProviderModule {
    @Binds
    @Singleton
    abstract fun bindTokenProvider(impl: UserPreferencesDataStore): TokenProvider

    @Binds
    @Singleton
    abstract fun bindGitHubEndpointProvider(impl: UserPreferencesDataStore): GitHubEndpointProvider

    @Binds
    @Singleton
    abstract fun bindNetworkAccelerationConfigProvider(
        impl: UserPreferencesDataStore,
    ): NetworkAccelerationConfigProvider
}
