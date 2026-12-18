package com.lithub.android.core.data

import com.lithub.android.core.database.AuthSessionStore
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubOAuthApi
import com.lithub.android.core.network.GitHubUserDto
import com.lithub.android.core.network.OAuthClientIdProvider
import com.lithub.android.core.network.PkceHelper
import com.lithub.android.core.network.UnauthorizedEventBus
import dagger.Lazy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import timber.log.Timber
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultAuthRepository internal constructor(
    private val oauthApi: Lazy<GitHubOAuthApi>,
    private val apiService: GitHubApiService,
    private val preferences: AuthSessionStore,
    private val litHubRepository: LitHubRepository,
    private val clientIdProvider: Optional<OAuthClientIdProvider>,
    private val unauthorizedEventBus: UnauthorizedEventBus,
    private val scope: CoroutineScope,
    autoStart: Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
) : AuthRepository {

    @Inject
    constructor(
        oauthApi: Lazy<GitHubOAuthApi>,
        apiService: GitHubApiService,
        preferences: UserPreferencesDataStore,
        litHubRepository: LitHubRepository,
        clientIdProvider: Optional<OAuthClientIdProvider>,
        unauthorizedEventBus: UnauthorizedEventBus,
    ) : this(
        oauthApi = oauthApi,
        apiService = apiService,
        preferences = preferences,
        litHubRepository = litHubRepository,
        clientIdProvider = clientIdProvider,
        unauthorizedEventBus = unauthorizedEventBus,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        autoStart = true,
    )

    private val sessionMutex = Mutex()

    private val _authState = MutableStateFlow<AuthState>(AuthState.Restoring)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    override val configuredClientId: Flow<String> = preferences.oauthClientIdFlow.map { custom ->
        custom?.trim()?.takeIf { it.isNotEmpty() }
            ?: defaultBuildClientId()
    }

    @Volatile
    private var pollingJob: Job? = null

    init {
        if (autoStart) {
            scope.launch {
                restoreSession()
            }
            scope.launch {
                observeUnauthorizedEvents()
            }
        }
    }

    internal suspend fun observeUnauthorizedEvents() {
        unauthorizedEventBus.events.collect {
            if (_authState.value is AuthState.SignedIn) {
                handleUnauthorizedSession()
            }
        }
    }

    internal suspend fun restoreSession() {
        val token = preferences.getAccessToken()
        if (token.isNullOrBlank()) {
            _authState.value = AuthState.SignedOut
            return
        }
        val cachedUser = preferences.cachedUserFlow.first()
        if (cachedUser != null) {
            _authState.value = AuthState.SignedIn(cachedUser)
        }
        runCatching {
            val remoteUser = apiService.getAuthenticatedUser().toModel()
            preferences.setCachedUser(remoteUser)
            _authState.value = AuthState.SignedIn(remoteUser)
            scope.launch { litHubRepository.refreshAll() }
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Unable to refresh GitHub user profile on startup")
            if (error is HttpException && error.code() == 401) {
                handleUnauthorizedSession()
            } else if (cachedUser == null) {
                _authState.value = AuthState.Error(GitHubErrorFormatter.format(error))
            }
        }
    }

    private suspend fun handleUnauthorizedSession() {
        sessionMutex.withLock {
            cancelPollingInternal()
            preferences.setPendingPkceSession(null)
            preferences.clearAuthSession()
            litHubRepository.clearLocalData()
            _authState.value = AuthState.Error(SESSION_EXPIRED_MESSAGE)
        }
    }

    override suspend fun startDeviceFlow(clientIdOverride: String?) {
        cancelPollingInternal()
        val clientId = resolveClientId(clientIdOverride)
        if (clientId.isNullOrBlank()) {
            _authState.value = AuthState.Error(
                "GitHub OAuth Client ID is not configured. Add one in Settings or sign in with a Personal Access Token.",
            )
            return
        }

        _authState.value = AuthState.RequestingCode
        val deviceCode = runCatching {
            oauthApi.get().requestDeviceCode(clientId = clientId)
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Device code request failed")
            _authState.value = AuthState.Error(GitHubErrorFormatter.format(error))
            return
        }

        if (!deviceCode.error.isNullOrBlank() ||
            deviceCode.deviceCode.isBlank() ||
            deviceCode.userCode.isBlank()
        ) {
            _authState.value = AuthState.Error(
                deviceCode.errorDescription ?: deviceCode.error ?: "Invalid response from GitHub Device Flow.",
            )
            return
        }

        _authState.value = AuthState.AwaitingDeviceApproval(
            userCode = deviceCode.userCode,
            verificationUri = deviceCode.verificationUri,
            expiresInSec = deviceCode.expiresIn,
        )

        pollingJob = scope.launch {
            pollForDeviceToken(
                clientId = clientId,
                deviceCode = deviceCode.deviceCode,
                initialIntervalSec = deviceCode.interval.coerceAtLeast(5),
                expiresInSec = deviceCode.expiresIn.coerceAtLeast(60),
            )
        }
    }

    private suspend fun pollForDeviceToken(
        clientId: String,
        deviceCode: String,
        initialIntervalSec: Int,
        expiresInSec: Int,
    ) {
        var intervalSec = initialIntervalSec
        val deadlineMs = System.currentTimeMillis() + expiresInSec * 1_000L

        while (scope.isActive && System.currentTimeMillis() < deadlineMs) {
            delay(intervalSec * 1_000L)
            val response = runCatching {
                oauthApi.get().pollDeviceToken(
                    clientId = clientId,
                    deviceCode = deviceCode,
                )
            }.getOrElse { error ->
                if (error is CancellationException) throw error
                Timber.w(error, "Device token polling network error; retrying")
                continue
            }

            val accessToken = response.accessToken
            if (!accessToken.isNullOrBlank()) {
                completeSignInWithToken(accessToken)
                return
            }

            when (response.error) {
                "authorization_pending" -> Unit
                "slow_down" -> {
                    val serverInterval = response.interval ?: (intervalSec + 5)
                    intervalSec = maxOf(intervalSec + 5, serverInterval)
                }
                "expired_token" -> {
                    _authState.value = AuthState.Error("Device code expired. Please request a new code.")
                    return
                }
                "access_denied" -> {
                    _authState.value = AuthState.Error("GitHub authorization was cancelled.")
                    return
                }
                else -> {
                    _authState.value = AuthState.Error(
                        response.errorDescription ?: response.error ?: "GitHub authorization failed.",
                    )
                    return
                }
            }
        }

        if (_authState.value is AuthState.AwaitingDeviceApproval) {
            _authState.value = AuthState.Error("Device code expired. Please request a new code.")
        }
    }

    override fun cancelDeviceFlow() {
        cancelPollingInternal()
        if (_authState.value !is AuthState.SignedIn) {
            _authState.value = AuthState.SignedOut
        }
    }

    override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? {
        val clientId = resolveClientId(clientIdOverride)
        if (clientId.isNullOrBlank()) {
            _authState.value = AuthState.Error(
                "GitHub OAuth Client ID is not configured. Add one in Settings or sign in with a Personal Access Token.",
            )
            return null
        }

        val verifier = PkceHelper.generateCodeVerifier()
        val challenge = PkceHelper.generateCodeChallenge(verifier)
        val state = PkceHelper.generateState()

        preferences.setPendingPkceSession(
            PendingPkceSession(
                clientId = clientId,
                codeVerifier = verifier,
                state = state,
                redirectUri = AuthRepository.DEFAULT_REDIRECT_URI,
                createdAtEpochMs = clock(),
            ),
        )

        return PkceHelper.buildAuthorizeUrl(
            clientId = clientId,
            redirectUri = AuthRepository.DEFAULT_REDIRECT_URI,
            codeChallenge = challenge,
            state = state,
        )
    }

    override suspend fun completePkceCallback(code: String, state: String) {
        val session = preferences.getPendingPkceSession()
        preferences.setPendingPkceSession(null)
        val isExpired = session == null || (clock() - session.createdAtEpochMs) > PKCE_SESSION_TTL_MS
        if (session == null || isExpired || session.state != state) {
            _authState.value = AuthState.Error("OAuth state verification failed. Please try signing in again.")
            return
        }
        _authState.value = AuthState.SigningIn

        val tokenResponse = runCatching {
            oauthApi.get().exchangePkceCode(
                clientId = session.clientId,
                code = code,
                redirectUri = session.redirectUri,
                codeVerifier = session.codeVerifier,
            )
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "PKCE token exchange failed")
            _authState.value = AuthState.Error(GitHubErrorFormatter.format(error))
            return
        }

        val accessToken = tokenResponse.accessToken
        if (accessToken.isNullOrBlank()) {
            _authState.value = AuthState.Error(
                tokenResponse.errorDescription ?: tokenResponse.error ?: "GitHub did not return an access token.",
            )
            return
        }

        completeSignInWithToken(accessToken)
    }

    override suspend fun signInWithPersonalAccessToken(token: String) {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) {
            _authState.value = AuthState.Error("Personal access token cannot be empty.")
            return
        }
        if (!trimmed.all { it in '\u0021'..'\u007e' }) {
            _authState.value = AuthState.Error("Personal access token contains invalid characters.")
            return
        }
        cancelPollingInternal()
        completeSignInWithToken(trimmed)
    }

    override suspend fun saveCustomClientId(clientId: String) {
        preferences.setOAuthClientId(clientId)
    }

    override suspend fun signOut() {
        sessionMutex.withLock {
            cancelPollingInternal()
            preferences.setPendingPkceSession(null)
            preferences.clearAuthSession()
            litHubRepository.clearLocalData()
            _authState.value = AuthState.SignedOut
        }
    }

    private suspend fun completeSignInWithToken(accessToken: String) {
        _authState.value = AuthState.SigningIn
        runCatching {
            preferences.setAccessToken(accessToken)
            val user = apiService.getAuthenticatedUser().toModel()
            preferences.setCachedUser(user)
            _authState.value = AuthState.SignedIn(user)
            scope.launch {
                litHubRepository.refreshAll()
            }
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to validate GitHub access token")
            preferences.clearAuthSession()
            _authState.value = AuthState.Error(GitHubErrorFormatter.format(error))
        }
    }

    private suspend fun resolveClientId(clientIdOverride: String?): String? {
        return clientIdOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: preferences.oauthClientIdFlow.first()?.trim()?.takeIf { it.isNotEmpty() }
            ?: defaultBuildClientId().takeIf { it.isNotEmpty() }
    }

    private fun defaultBuildClientId(): String =
        clientIdProvider.orElse(null)?.defaultClientId?.trim().orEmpty()

    private fun cancelPollingInternal() {
        pollingJob?.cancel()
        pollingJob = null
    }

    companion object {
        const val SESSION_EXPIRED_MESSAGE: String =
            "Your GitHub session has expired or was revoked. Please sign in again."
        internal const val PKCE_SESSION_TTL_MS: Long = 10L * 60L * 1_000L
    }
}

private fun GitHubUserDto.toModel(): GitHubUser = GitHubUser(
    login = login,
    name = name?.takeIf { it.isNotBlank() } ?: login,
    avatarUrl = avatarUrl,
    bio = bio.orEmpty(),
    publicRepos = publicRepos,
    followers = followers,
)
