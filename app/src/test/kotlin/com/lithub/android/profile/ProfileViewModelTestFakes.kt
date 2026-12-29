package com.lithub.android.profile

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UpdateUserProfileRequest
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

internal class FakePreferencesAdapter(
    initialUser: GitHubUser? = null,
    initialAccounts: List<StoredAccount> = emptyList(),
    initialActiveLogin: String? = initialUser?.login,
    initialActiveKey: String? = initialAccounts.firstOrNull()?.accountKey,
) : ProfilePreferencesAdapter {
    override val cachedUserFlow = MutableStateFlow(initialUser)
    override val accounts = MutableStateFlow(initialAccounts)
    override val activeAccountLogin = MutableStateFlow(initialActiveLogin)
    override val activeAccountKey = MutableStateFlow(initialActiveKey)
    override val host: String = StoredAccount.DEFAULT_HOST
    override val apiBaseUrl: String = StoredAccount.DEFAULT_API_BASE_URL

    override suspend fun getAccessToken(): String? = "ghp_test"

    override suspend fun saveCachedContributionCalendar(
        login: String,
        calendar: ContributionCalendar,
    ) = Unit
}

internal class FakeAuthRepository(
    initialState: AuthState,
    var switchResult: Boolean = true,
    var removeResult: Boolean = true,
) : AuthRepository {
    val stateFlow = MutableStateFlow(initialState)
    override val authState: StateFlow<AuthState> = stateFlow
    override val configuredClientId: Flow<String> = MutableStateFlow("")

    override suspend fun startDeviceFlow(clientIdOverride: String?): Result<Unit> = Result.success(Unit)

    override fun cancelDeviceFlow() = Unit

    override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? = null

    override suspend fun completePkceCallback(
        code: String,
        state: String,
    ): Result<AuthSession> = Result.failure(UnsupportedOperationException())

    override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> =
        Result.failure(UnsupportedOperationException())

    override suspend fun saveCustomClientId(clientId: String) = Unit

    override suspend fun switchAccount(
        login: String,
        host: String?,
    ): Boolean = switchResult

    override suspend fun removeAccount(
        login: String,
        host: String?,
    ): Boolean = removeResult

    override suspend fun signOut() {
        stateFlow.value = AuthState.SignedOut
    }
}

internal class FakeProfileRepository(
    var refreshAllProvider: suspend () -> Result<Unit> = { Result.success(Unit) },
    var userProfileProvider: suspend () -> Result<UserProfileDetail> = {
        Result.success(UserProfileDetail(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png"))
    },
    var calendarProvider: suspend () -> Result<ContributionCalendar> = {
        Result.success(ContributionCalendar())
    },
    var pinnedReposProvider: suspend () -> Result<List<RepoSummary>> = {
        Result.success(emptyList())
    },
    var eventsProvider: suspend () -> Result<List<GitHubEventItem>> = {
        Result.success(emptyList())
    },
) : LitHubRepository by unimplementedRepo {
    var changeStatusProvider: suspend (String?, String?, Boolean, String?) -> Result<UserStatus?> = {
        emoji,
        message,
        busy,
        expiresAt,
        ->
        val status =
            UserStatus(
                emoji = emoji.orEmpty(),
                message = message.orEmpty(),
                indicatesLimitedAvailability = busy,
                expiresAt = expiresAt.orEmpty(),
            ).takeUnless { it.isEmpty }
        Result.success(status)
    }
    var updateProfileProvider: suspend (UpdateUserProfileRequest) -> Result<UserProfileDetail> = { req ->
        Result.success(
            UserProfileDetail(
                login = "octocat",
                name = req.name ?: "Octocat",
                avatarUrl = "https://example/a.png",
                bio = req.bio ?: "",
                company = req.company ?: "",
                location = req.location ?: "",
                blog = req.blog ?: "",
                twitterUsername = req.twitterUsername ?: "",
            ),
        )
    }
    val fetchCount = AtomicInteger(0)
    val repoCountFlow = MutableStateFlow(0)
    val activePrCountFlow = MutableStateFlow(0)
    val topActivePrsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
    val unreadNotificationCountFlow = MutableStateFlow(0)
    val topReposFlow = MutableStateFlow<List<RepoSummary>>(emptyList())
    val requestedTopRepoLimits = mutableListOf<Int>()
    val requestedTopPrLimits = mutableListOf<Int>()

    override fun observeAllRepos(): Flow<List<RepoSummary>> = MutableStateFlow(emptyList())

    override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = MutableStateFlow(emptyList())

    override fun observeNotifications(): Flow<List<NotificationItem>> = MutableStateFlow(emptyList())

    override fun observeRepoCount(): Flow<Int> = repoCountFlow

    override fun observeTopRepos(limit: Int): Flow<List<RepoSummary>> {
        requestedTopRepoLimits += limit
        return topReposFlow
    }

    override fun observeActivePullRequestCount(): Flow<Int> = activePrCountFlow

    override fun observeTopActivePullRequests(limit: Int): Flow<List<PullRequestDetail>> {
        requestedTopPrLimits += limit
        return topActivePrsFlow
    }

    override fun observeUnreadNotificationCount(): Flow<Int> = unreadNotificationCountFlow

    override suspend fun refreshAll(): Result<Unit> = refreshAllProvider()

    override suspend fun refreshAll(force: Boolean): Result<Unit> = refreshAllProvider()

    override suspend fun getUserProfile(username: String): Result<UserProfileDetail> {
        fetchCount.incrementAndGet()
        return userProfileProvider()
    }

    override suspend fun getUserContributionCalendar(username: String): Result<ContributionCalendar> =
        calendarProvider()

    override suspend fun getUserPinnedRepos(username: String): Result<List<RepoSummary>> = pinnedReposProvider()

    override suspend fun getUserPublicEvents(
        username: String,
        isOrganization: Boolean,
    ): Result<List<GitHubEventItem>> = eventsProvider()

    override suspend fun changeUserStatus(
        emoji: String?,
        message: String?,
        limitedAvailability: Boolean,
        expiresAt: String?,
    ): Result<UserStatus?> = changeStatusProvider(emoji, message, limitedAvailability, expiresAt)

    override suspend fun updateAuthenticatedUserProfile(request: UpdateUserProfileRequest): Result<UserProfileDetail> =
        updateProfileProvider(request)

    private companion object {
        val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
            } as LitHubRepository
    }
}
