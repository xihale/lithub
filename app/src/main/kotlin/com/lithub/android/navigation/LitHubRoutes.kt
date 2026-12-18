package com.lithub.android.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object TabsHostKey : NavKey

@Serializable
sealed interface LitHubRoute : NavKey {
    @Serializable
    data object Today : LitHubRoute

    @Serializable
    data object Inbox : LitHubRoute

    @Serializable
    data object Explore : LitHubRoute

    @Serializable
    data object Profile : LitHubRoute

    @Serializable
    data class Repo(val owner: String, val name: String) : LitHubRoute

    @Serializable
    data class PrDetail(val repoFullName: String, val number: Int) : LitHubRoute

    @Serializable
    data class DiffReview(val repoFullName: String, val number: Int) : LitHubRoute
}

@Serializable
data class UserProfileRoute(
    val username: String,
    val initialTab: Int = 0,
    val initialSocialSegment: Int = 0,
) : LitHubRoute

@Serializable
data class IssueDetailRoute(val owner: String, val repo: String, val number: Int) : LitHubRoute
