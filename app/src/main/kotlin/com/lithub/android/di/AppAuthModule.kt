package com.lithub.android.di

import com.lithub.android.BuildConfig
import com.lithub.android.core.network.OAuthClientIdProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BuildConfigOAuthClientIdProvider
    @Inject
    constructor() : OAuthClientIdProvider {
        override val defaultClientId: String = BuildConfig.GITHUB_CLIENT_ID
    }

@Module
@InstallIn(SingletonComponent::class)
abstract class AppAuthModule {
    @Binds
    @Singleton
    abstract fun bindOAuthClientIdProvider(impl: BuildConfigOAuthClientIdProvider): OAuthClientIdProvider
}
