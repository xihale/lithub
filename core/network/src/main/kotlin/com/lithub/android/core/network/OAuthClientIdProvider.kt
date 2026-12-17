package com.lithub.android.core.network

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class GitHubClientId

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class GitHubOAuthRetrofit

interface OAuthClientIdProvider {
    val defaultClientId: String
}
