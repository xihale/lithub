package com.lithub.android.core.data

import com.lithub.android.core.database.AuthSessionStore
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.TokenReadResult
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.TokenRefreshResult
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubOAuthApi
import com.lithub.android.core.network.GitHubUserDto
import com.lithub.android.core.network.OAuthClientIdProvider
import com.lithub.android.core.network.PkceHelper
import com.lithub.android.core.network.UnauthorizedEventBus
import dagger.Lazy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import timber.log.Timber
import java.security.MessageDigest
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultAuthRepository private constructor(
    private val oauthApi: Lazy<GitHubOAuthApi>,
    private val apiServiceProvider: () -> GitHubApiService,
    private val preferences: AuthSessionStore,
    private val litHubRepositoryProvider: () -> LitHubRepository,
    private val clientIdProvider: Optional<OAuthClientIdProvider>,
    private val unauthorizedEventBus: UnauthorizedEventBus,
    private val scope: CoroutineScope,
    private val autoStart: Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
) : AuthRepository, TokenRefresher {

    internal constructor(
        oauthApi: Lazy<GitHubOAuthApi>,
        apiService: GitHubApiService,
        preferences: AuthSessionStore,
        litHubRepository: LitHubRepository,
        clientIdProvider: Optional<OAuthClientIdProvider>,
        unauthorizedEventBus: UnauthorizedEventBus,
        scope: CoroutineScope,
        autoStart: Boolean,
        clock: () -> Long = System::currentTimeMillis,
    ) : this(
        oauthApi = oauthApi,
        apiServiceProvider = { apiService },
        preferences = preferences,
        litHubRepositoryProvider = { litHubRepository },
        clientIdProvider = clientIdProvider,
        unauthorizedEventBus = unauthorizedEventBus,
        scope = scope,
        autoStart = autoStart,
        clock = clock,
    )

    @Inject
    constructor(
        oauthApi: Lazy<GitHubOAuthApi>,
        apiService: Lazy<GitHubApiService>,
        preferences: UserPreferencesDataStore,
        litHubRepository: Lazy<LitHubRepository>,
        clientIdProvider: Optional<OAuthClientIdProvider>,
        unauthorizedEventBus: UnauthorizedEventBus,
    ) : this(
        oauthApi = oauthApi,
        apiServiceProvider = { apiService.get() },
        preferences = preferences,
        litHubRepositoryProvider = { litHubRepository.get() },
        clientIdProvider = clientIdProvider,
        unauthorizedEventBus = unauthorizedEventBus,
        scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, throwable ->
                Timber.e(throwable, "Uncaught exception in AuthRepository background scope")
            },
        ),
        autoStart = true,
    )

    private val apiService: GitHubApiService
        get() = apiServiceProvider()

    private val litHubRepository: LitHubRepository
        get() = litHubRepositoryProvider()

    private val sessionMutex = Mutex()
    private val _secondaryAuthErrors = MutableSharedFlow<String>(extraBufferCapacity = 4)
    private val _signInCompletions = MutableSharedFlow<AuthSession>(extraBufferCapacity = 4)

    @Volatile
    private var pendingRestoreSignedInState: AuthState.SignedIn? = null

    private val _authState = MutableStateFlow<AuthState>(
        if (autoStart) {
            val snapshot = preferences.getCachedFastSessionSnapshot()
            val cachedUser = snapshot?.cachedUser
            when {
                snapshot == null -> AuthState.Restoring
                !snapshot.hasStoredCredentials -> AuthState.SignedOut
                cachedUser != null -> AuthState.SignedIn(cachedUser)
                else -> AuthState.Restoring
            }
        } else {
            AuthState.Restoring
        },
    )
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()
    override val secondaryAuthErrors: Flow<String> = _secondaryAuthErrors.asSharedFlow()
    override val signInCompletions: Flow<AuthSession> = _signInCompletions.asSharedFlow()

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
                handleUnauthorizedEvent()
            }
        }
    }

    internal suspend fun restoreSession() {
        var cachedUser: GitHubUser? = null
        var shouldDelayForFirstFrame = false

        val earlyExit = sessionMutex.withLock {
            val fastSnapshot = preferences.getFastSessionSnapshot()
            if (fastSnapshot != null) {
                if (!fastSnapshot.hasStoredCredentials) {
                    _authState.value = AuthState.SignedOut
                    return@withLock true
                }
                val snapshotUser = fastSnapshot.cachedUser
                if (snapshotUser != null) {
                    cachedUser = snapshotUser
                    // Unblock UI / splash immediately without waiting for AndroidKeyStore IPC.
                    _authState.value = AuthState.SignedIn(snapshotUser)
                    shouldDelayForFirstFrame = autoStart
                }
            }
            false
        }
        if (earlyExit) return

        if (shouldDelayForFirstFrame) {
            // Let first-frame composition & draw finish before starting Keystore/OkHttp init.
            delay(POST_FIRST_FRAME_VALIDATION_DELAY_MS)
        }

        var tokenBeforeCall = sessionMutex.withLock {
            if (_authState.value is AuthState.SignedOut) return
            when (val tokenResult = preferences.readAccessToken()) {
                TokenReadResult.Missing -> {
                    _authState.value = AuthState.SignedOut
                    return
                }
                is TokenReadResult.TransientError -> {
                    Timber.w(tokenResult.cause, "Transient Keystore/storage failure reading access token")
                    if (cachedUser == null) {
                        _authState.value = AuthState.Error(KEYSTORE_UNLOCK_ERROR_MESSAGE)
                    }
                    return
                }
                is TokenReadResult.Present -> {
                    if (cachedUser == null) {
                        val storedUser = preferences.cachedUserFlow.first()
                        if (storedUser != null) {
                            cachedUser = storedUser
                            _authState.value = AuthState.SignedIn(storedUser)
                        }
                    }
                    tokenResult.token
                }
            }
        }

        val accountKeyBeforeCall = findActiveAccount()?.accountKey
        val activeAccount = findActiveAccount()
        val expiresAtMs = activeAccount?.accessTokenExpiresAtEpochMs
        if (activeAccount?.refreshToken != null &&
            expiresAtMs != null &&
            clock() + TOKEN_REFRESH_LEAD_TIME_MS >= expiresAtMs
        ) {
            val refreshedToken = sessionMutex.withLock {
                if (_authState.value is AuthState.SignedOut ||
                    preferences.getAccessToken() != tokenBeforeCall
                ) {
                    return@withLock null
                }
                when (tryRefreshActiveSessionLocked()) {
                    TokenRefreshResult.Refreshed -> preferences.getAccessToken()
                    TokenRefreshResult.PermanentFailure -> {
                        clearSessionAsExpiredLocked()
                        return
                    }
                    TokenRefreshResult.NoRefreshToken, TokenRefreshResult.TransientFailure -> null
                }
            }
            if (refreshedToken != null) {
                tokenBeforeCall = refreshedToken
            }
        }

        runCatching {
            val remoteUser = apiService.getAuthenticatedUser().toModel()
            val applied = sessionMutex.withLock {
                val currentAccountKey = findActiveAccount()?.accountKey
                val sameSession = preferences.getAccessToken() == tokenBeforeCall ||
                    (accountKeyBeforeCall != null && currentAccountKey == accountKeyBeforeCall)
                if (_authState.value is AuthState.SignedOut || !sameSession) {
                    return@withLock false
                }
                preferences.setCachedUser(remoteUser)
                _authState.value = AuthState.SignedIn(remoteUser)
                true
            }
            if (applied) {
                scope.launch { litHubRepository.refreshAll() }
            }
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Unable to refresh GitHub user profile on startup")
            if (error is HttpException && error.code() == 401) {
                val refreshedAfter401 = sessionMutex.withLock {
                    if (_authState.value is AuthState.SignedOut) {
                        return@withLock false
                    }
                    val currentToken = preferences.getAccessToken()
                    if (currentToken != null && currentToken != tokenBeforeCall) {
                        // Already rotated by interceptor during the request; do not burn another refresh token.
                        return@withLock true
                    }
                    when (tryRefreshActiveSessionLocked()) {
                        TokenRefreshResult.Refreshed -> {
                            Timber.i("Refreshed GitHub access token on startup after 401")
                            true
                        }
                        TokenRefreshResult.TransientFailure -> {
                            Timber.w("Skipping startup session clear after 401: token refresh failed transiently")
                            false
                        }
                        TokenRefreshResult.NoRefreshToken, TokenRefreshResult.PermanentFailure -> {
                            clearSessionAsExpiredLocked()
                            false
                        }
                    }
                }
                if (refreshedAfter401) {
                    scope.launch { litHubRepository.refreshAll() }
                }
            } else {
                sessionMutex.withLock {
                    if (cachedUser == null && _authState.value !is AuthState.SignedOut) {
                        _authState.value = AuthState.Error(GitHubErrorFormatter.format(error))
                    }
                }
            }
        }
    }

    override suspend fun refreshOnUnauthorized(failedToken: String?): TokenRefreshResult {
        val result = sessionMutex.withLock {
            if (_authState.value is AuthState.SignedOut) return@withLock TokenRefreshResult.NoRefreshToken
            val currentToken = preferences.getAccessToken()
            if (currentToken.isNullOrBlank()) return@withLock TokenRefreshResult.NoRefreshToken
            if (!failedToken.isNullOrBlank() && currentToken != failedToken) {
                // Another concurrent request already rotated the token.
                return@withLock TokenRefreshResult.Refreshed
            }

            when (val outcome = tryRefreshActiveSessionLocked()) {
                TokenRefreshResult.Refreshed -> {
                    Timber.i("Refreshed GitHub access token after 401")
                    outcome
                }
                TokenRefreshResult.TransientFailure -> {
                    Timber.w("Skipping session clear after 401: token refresh failed transiently")
                    outcome
                }
                TokenRefreshResult.NoRefreshToken, TokenRefreshResult.PermanentFailure -> {
                    Timber.w("Clearing expired session after 401 (outcome=%s)", outcome)
                    clearSessionAsExpiredLocked()
                    outcome
                }
            }
        }
        return result
    }

    override suspend fun refreshIfExpiringSoon(): TokenRefreshResult {
        val tokenResult = preferences.readAccessToken()
        if (tokenResult !is TokenReadResult.Present) {
            return TokenRefreshResult.NoRefreshToken
        }
        val activeAccount = findActiveAccount() ?: return TokenRefreshResult.NoRefreshToken
        val expiresAtMs = activeAccount.accessTokenExpiresAtEpochMs
        if (activeAccount.refreshToken.isNullOrBlank() || expiresAtMs == null) {
            return TokenRefreshResult.NoRefreshToken
        }
        if (clock() + TOKEN_REFRESH_LEAD_TIME_MS < expiresAtMs) {
            return TokenRefreshResult.Refreshed
        }
        return sessionMutex.withLock {
            if (_authState.value is AuthState.SignedOut) return@withLock TokenRefreshResult.NoRefreshToken
            val currentAccount = findActiveAccount() ?: return@withLock TokenRefreshResult.NoRefreshToken
            val currentExpiry = currentAccount.accessTokenExpiresAtEpochMs
            if (currentAccount.refreshToken.isNullOrBlank() || currentExpiry == null) {
                return@withLock TokenRefreshResult.NoRefreshToken
            }
            if (clock() + TOKEN_REFRESH_LEAD_TIME_MS < currentExpiry) {
                return@withLock TokenRefreshResult.Refreshed
            }
            when (val outcome = tryRefreshActiveSessionLocked()) {
                TokenRefreshResult.Refreshed -> {
                    Timber.i("Proactively refreshed expiring GitHub access token")
                    outcome
                }
                TokenRefreshResult.PermanentFailure -> {
                    Timber.w("Clearing expired session after permanent proactive refresh failure")
                    clearSessionAsExpiredLocked()
                    outcome
                }
                TokenRefreshResult.NoRefreshToken, TokenRefreshResult.TransientFailure -> outcome
            }
        }
    }

    private suspend fun handleUnauthorizedEvent() {
        val refreshed = refreshOnUnauthorized(failedToken = null) == TokenRefreshResult.Refreshed
        if (refreshed) {
            scope.launch { litHubRepository.refreshAll() }
        }
    }

    private fun findActiveAccount(): StoredAccount? {
        val accounts = preferences.accounts.value
        val activeKey = preferences.activeAccountKey.value
        val activeLogin = preferences.activeAccountLogin.value
        return when {
            !activeKey.isNullOrBlank() -> accounts.firstOrNull { it.accountKey == activeKey }
            !activeLogin.isNullOrBlank() -> accounts.firstOrNull { it.login.equals(activeLogin, ignoreCase = true) }
            else -> accounts.firstOrNull()
        }
    }

    private suspend fun tryRefreshActiveSessionLocked(): TokenRefreshResult {
        val activeAccount = findActiveAccount() ?: run {
            Timber.w("OAuth token refresh skipped: no active stored account")
            return TokenRefreshResult.NoRefreshToken
        }
        val refreshToken = activeAccount.refreshToken?.takeIf { it.isNotBlank() } ?: run {
            Timber.w("OAuth token refresh skipped: no refresh token (authMethod=%s)", activeAccount.authMethod)
            return TokenRefreshResult.NoRefreshToken
        }
        val clientId = activeAccount.oauthClientId?.takeIf { it.isNotBlank() }
            ?: resolveClientId(null)
            ?: run {
                Timber.w("OAuth token refresh skipped: missing OAuth clientId (authMethod=%s)", activeAccount.authMethod)
                return TokenRefreshResult.NoRefreshToken
            }

        val response = try {
            oauthApi.get().refreshAccessToken(
                clientId = clientId,
                refreshToken = refreshToken,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            Timber.w(e, "OAuth token refresh failed with HTTP %d (authMethod=%s)", e.code(), activeAccount.authMethod)
            return if (e.code() in PERMANENT_REFRESH_HTTP_CODES) {
                TokenRefreshResult.PermanentFailure
            } else {
                TokenRefreshResult.TransientFailure
            }
        } catch (e: Throwable) {
            Timber.w(e, "OAuth token refresh failed transiently (authMethod=%s)", activeAccount.authMethod)
            return TokenRefreshResult.TransientFailure
        }

        val newAccessToken = response.accessToken?.takeIf { it.isNotBlank() }
        if (newAccessToken == null) {
            val errorCode = response.error?.trim()?.lowercase()
            Timber.w(
                "OAuth token refresh returned no access token (authMethod=%s, error=%s, description=%s)",
                activeAccount.authMethod,
                errorCode,
                response.errorDescription,
            )
            return if (errorCode != null && errorCode in PERMANENT_REFRESH_ERROR_CODES) {
                TokenRefreshResult.PermanentFailure
            } else {
                TokenRefreshResult.TransientFailure
            }
        }

        val updatedAccount = activeAccount.copy(
            accessToken = newAccessToken,
            refreshToken = response.refreshToken?.takeIf { it.isNotBlank() } ?: refreshToken,
            accessTokenExpiresAtEpochMs = response.expiresIn?.takeIf { it > 0L }?.let { clock() + it * 1_000L },
            oauthClientId = clientId,
        )
        preferences.addOrUpdateAccount(updatedAccount)
        Timber.i(
            "OAuth token refresh succeeded (authMethod=%s, expiresIn=%s, rotated=%s)",
            activeAccount.authMethod,
            response.expiresIn,
            !response.refreshToken.isNullOrBlank(),
        )
        return TokenRefreshResult.Refreshed
    }

    private suspend fun handleUnauthorizedSession() {
        sessionMutex.withLock {
            clearSessionAsExpiredLocked()
        }
    }

    private suspend fun clearSessionAsExpiredLocked() {
        cancelPollingInternal()
        pendingRestoreSignedInState = null
        preferences.setPendingPkceSession(null)
        preferences.clearAuthSession()
        litHubRepository.clearLocalData()
        _authState.value = AuthState.Error(SESSION_EXPIRED_MESSAGE)
    }

    override suspend fun startDeviceFlow(clientIdOverride: String?): Result<Unit> {
        cancelPollingInternal()
        val previousSignedInState = (_authState.value as? AuthState.SignedIn) ?: pendingRestoreSignedInState
        val clientId = resolveClientId(clientIdOverride)
        if (clientId.isNullOrBlank()) {
            val message = "GitHub OAuth Client ID is not configured. Add one in Settings or sign in with a Personal Access Token."
            reportAuthError(message, restoreStateOverride = previousSignedInState)
            return Result.failure(IllegalStateException(message))
        }

        pendingRestoreSignedInState = previousSignedInState
        _authState.value = AuthState.RequestingCode
        val deviceCode = runCatching {
            oauthApi.get().requestDeviceCode(clientId = clientId)
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Device code request failed")
            reportAuthError(GitHubErrorFormatter.format(error), restoreStateOverride = previousSignedInState)
            return Result.failure(error)
        }

        if (!deviceCode.error.isNullOrBlank() ||
            deviceCode.deviceCode.isBlank() ||
            deviceCode.userCode.isBlank()
        ) {
            val message = deviceCode.errorDescription ?: deviceCode.error ?: "Invalid response from GitHub Device Flow."
            reportAuthError(message, restoreStateOverride = previousSignedInState)
            return Result.failure(IllegalStateException(message))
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
                restoreStateOnFailure = previousSignedInState,
            )
        }
        return Result.success(Unit)
    }

    private suspend fun pollForDeviceToken(
        clientId: String,
        deviceCode: String,
        initialIntervalSec: Int,
        expiresInSec: Int,
        restoreStateOnFailure: AuthState.SignedIn?,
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
                completeSignInWithToken(
                    accessToken = accessToken,
                    refreshToken = response.refreshToken,
                    expiresInSec = response.expiresIn,
                    oauthClientId = clientId,
                    authMethod = "device",
                    restoreStateOnFailure = restoreStateOnFailure,
                )
                return
            }

            when (response.error) {
                "authorization_pending" -> Unit
                "slow_down" -> {
                    val serverInterval = response.interval ?: (intervalSec + 5)
                    intervalSec = maxOf(intervalSec + 5, serverInterval)
                }
                "expired_token" -> {
                    reportAuthError(
                        "Device code expired. Please request a new code.",
                        restoreStateOverride = restoreStateOnFailure,
                    )
                    return
                }
                "access_denied" -> {
                    reportAuthError(
                        "GitHub authorization was cancelled.",
                        restoreStateOverride = restoreStateOnFailure,
                    )
                    return
                }
                else -> {
                    reportAuthError(
                        response.errorDescription ?: response.error ?: "GitHub authorization failed.",
                        restoreStateOverride = restoreStateOnFailure,
                    )
                    return
                }
            }
        }

        if (_authState.value is AuthState.AwaitingDeviceApproval) {
            reportAuthError(
                "Device code expired. Please request a new code.",
                restoreStateOverride = restoreStateOnFailure,
            )
        }
    }

    override fun cancelDeviceFlow() {
        cancelPollingInternal()
        val restoreState = pendingRestoreSignedInState
        pendingRestoreSignedInState = null
        if (restoreState != null) {
            _authState.value = restoreState
        } else if (_authState.value !is AuthState.SignedIn) {
            _authState.value = AuthState.SignedOut
        }
    }

    override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? {
        val previousSignedInState = (_authState.value as? AuthState.SignedIn) ?: pendingRestoreSignedInState
        val clientId = resolveClientId(clientIdOverride)
        if (clientId.isNullOrBlank()) {
            reportAuthError(
                "GitHub OAuth Client ID is not configured. Add one in Settings or sign in with a Personal Access Token.",
                restoreStateOverride = previousSignedInState,
            )
            return null
        }

        return runCatching {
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

            PkceHelper.buildAuthorizeUrl(
                clientId = clientId,
                redirectUri = AuthRepository.DEFAULT_REDIRECT_URI,
                codeChallenge = challenge,
                state = state,
            )
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to build PKCE authorization URI")
            reportAuthError(
                "Unable to start GitHub sign-in. Please try again.",
                restoreStateOverride = previousSignedInState,
            )
            null
        }
    }

    override suspend fun completePkceCallback(code: String, state: String): Result<AuthSession> {
        val session = preferences.getPendingPkceSession()
            ?: return Result.failure(IllegalStateException("No pending OAuth session."))
        val previousSignedInState = (_authState.value as? AuthState.SignedIn) ?: pendingRestoreSignedInState
        val isExpired = (clock() - session.createdAtEpochMs) > PKCE_SESSION_TTL_MS
        if (isExpired) {
            preferences.setPendingPkceSession(null)
            val message = "OAuth state verification failed. Please try signing in again."
            reportAuthError(message, restoreStateOverride = previousSignedInState)
            return Result.failure(IllegalStateException(message))
        }
        val stateMatches = MessageDigest.isEqual(
            session.state.toByteArray(Charsets.UTF_8),
            state.toByteArray(Charsets.UTF_8),
        )
        if (!stateMatches) {
            val message = "OAuth state verification failed. Please try signing in again."
            reportAuthError(message, restoreStateOverride = previousSignedInState)
            return Result.failure(IllegalStateException(message))
        }
        preferences.setPendingPkceSession(null)
        pendingRestoreSignedInState = previousSignedInState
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
            reportAuthError(GitHubErrorFormatter.format(error), restoreStateOverride = previousSignedInState)
            return Result.failure(error)
        }

        val accessToken = tokenResponse.accessToken
        if (accessToken.isNullOrBlank()) {
            val message = tokenResponse.errorDescription ?: tokenResponse.error ?: "GitHub did not return an access token."
            reportAuthError(message, restoreStateOverride = previousSignedInState)
            return Result.failure(IllegalStateException(message))
        }

        return completeSignInWithToken(
            accessToken = accessToken,
            refreshToken = tokenResponse.refreshToken,
            expiresInSec = tokenResponse.expiresIn,
            oauthClientId = session.clientId,
            authMethod = "pkce",
            restoreStateOnFailure = previousSignedInState,
        )
    }

    override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) {
            val message = "Personal access token cannot be empty."
            reportAuthError(message)
            return Result.failure(IllegalArgumentException(message))
        }
        if (!trimmed.all { it in '\u0021'..'\u007e' }) {
            val message = "Personal access token contains invalid characters."
            reportAuthError(message)
            return Result.failure(IllegalArgumentException(message))
        }
        cancelPollingInternal()
        return completeSignInWithToken(trimmed)
    }

    override suspend fun signInWithEnterprisePat(host: String, token: String): Result<AuthSession> {
        val endpoint = GitHubEndpointProvider.normalizeHost(host)
            ?: run {
                val message = "Enter a valid HTTPS GitHub Enterprise host (e.g. github.company.com)."
                reportAuthError(message)
                return Result.failure(IllegalArgumentException(message))
            }
        val trimmedToken = token.trim()
        if (trimmedToken.isEmpty()) {
            val message = "Personal access token cannot be empty."
            reportAuthError(message)
            return Result.failure(IllegalArgumentException(message))
        }
        if (!trimmedToken.all { it in '\u0021'..'\u007e' }) {
            val message = "Personal access token contains invalid characters."
            reportAuthError(message)
            return Result.failure(IllegalArgumentException(message))
        }

        return sessionMutex.withLock {
            cancelPollingInternal()
            val previousState = _authState.value
            val restoreState = (previousState as? AuthState.SignedIn) ?: pendingRestoreSignedInState
            val previousAccountKey = preferences.activeAccountKey.value
            if (restoreState == null && previousState !is AuthState.SignedIn) {
                _authState.value = AuthState.SigningIn
            }
            runCatching {
                val user = validateCredentialsForEndpoint(
                    apiBaseUrl = endpoint.apiBaseUrl,
                    accessToken = trimmedToken,
                )
                val account = StoredAccount(
                    login = user.login,
                    displayName = user.name.takeIf { it.isNotBlank() },
                    avatarUrl = user.avatarUrl.takeIf { it.isNotBlank() },
                    accessToken = trimmedToken,
                    authMethod = if (endpoint.host == StoredAccount.DEFAULT_HOST) "token" else "enterprise_pat",
                    host = endpoint.host,
                    apiBaseUrl = endpoint.apiBaseUrl,
                    webBaseUrl = endpoint.webBaseUrl,
                )
                if (previousAccountKey != null && previousAccountKey != account.accountKey) {
                    litHubRepository.clearLocalData()
                }
                preferences.commitSignedInAccount(account = account, user = user)
                pendingRestoreSignedInState = null
                _authState.value = AuthState.SignedIn(user)
                scope.launch {
                    litHubRepository.refreshAll()
                }
                AuthSession(
                    user = user,
                    host = endpoint.host,
                    apiBaseUrl = endpoint.apiBaseUrl,
                    webBaseUrl = endpoint.webBaseUrl,
                ).also { session ->
                    _signInCompletions.tryEmit(session)
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Timber.w(error, "Failed to validate GitHub Enterprise access token")
                // Never wipe existing stored accounts when validating new credentials fails.
                reportAuthError(GitHubErrorFormatter.format(error), restoreStateOverride = restoreState)
            }
        }
    }

    override suspend fun saveCustomClientId(clientId: String) {
        preferences.setOAuthClientId(clientId)
    }

    override suspend fun switchAccount(login: String, host: String?): Boolean {
        val target = sessionMutex.withLock {
            cancelPollingInternal()
            pendingRestoreSignedInState = null
            val switched = preferences.switchAccount(login, host)
            if (!switched) return false
            val activeKey = preferences.activeAccountKey.value
            val resolved = preferences.accounts.value.firstOrNull { account ->
                if (!activeKey.isNullOrBlank()) {
                    account.accountKey == activeKey
                } else if (!host.isNullOrBlank()) {
                    account.normalizedHost == StoredAccount.normalizeHostKey(host) &&
                        account.login.equals(login.trim(), ignoreCase = true)
                } else {
                    account.login.equals(login.trim(), ignoreCase = true)
                }
            } ?: return false
            litHubRepository.clearLocalData()
            _authState.value = AuthState.SignedIn(resolved.toPlaceholderUser())
            resolved
        }
        launchAccountRefresh(target.accountKey)
        return true
    }

    override suspend fun removeAccount(login: String, host: String?): Boolean {
        val nextActiveKeyToRefresh = sessionMutex.withLock {
            cancelPollingInternal()
            pendingRestoreSignedInState = null
            val previousActiveKey = preferences.activeAccountKey.value
            val nextActive = preferences.removeAccount(login, host)
            when {
                nextActive == null -> {
                    litHubRepository.clearLocalData()
                    _authState.value = AuthState.SignedOut
                    null
                }
                previousActiveKey != nextActive.accountKey -> {
                    litHubRepository.clearLocalData()
                    _authState.value = AuthState.SignedIn(nextActive.toPlaceholderUser())
                    nextActive.accountKey
                }
                else -> null
            }
        }
        if (nextActiveKeyToRefresh != null) {
            launchAccountRefresh(nextActiveKeyToRefresh)
        }
        return true
    }

    override suspend fun clearAccountData() {
        sessionMutex.withLock {
            litHubRepository.clearLocalData()
        }
    }

    override suspend fun signOut() {
        sessionMutex.withLock {
            cancelPollingInternal()
            pendingRestoreSignedInState = null
            preferences.setPendingPkceSession(null)
            preferences.clearAuthSession()
            litHubRepository.clearLocalData()
            _authState.value = AuthState.SignedOut
        }
    }

    private suspend fun completeSignInWithToken(
        accessToken: String,
        refreshToken: String? = null,
        expiresInSec: Long? = null,
        oauthClientId: String? = null,
        authMethod: String = "token",
        restoreStateOnFailure: AuthState.SignedIn? = null,
    ): Result<AuthSession> {
        return sessionMutex.withLock {
            val previousState = _authState.value
            val restoreState = restoreStateOnFailure
                ?: (previousState as? AuthState.SignedIn)
                ?: pendingRestoreSignedInState
            val previousAccountKey = preferences.activeAccountKey.value
            if (restoreState == null && previousState !is AuthState.SignedIn) {
                _authState.value = AuthState.SigningIn
            }
            runCatching {
                val user = validateCredentialsForEndpoint(
                    apiBaseUrl = StoredAccount.DEFAULT_API_BASE_URL,
                    accessToken = accessToken,
                )
                val account = StoredAccount(
                    login = user.login,
                    displayName = user.name.takeIf { it.isNotBlank() },
                    avatarUrl = user.avatarUrl.takeIf { it.isNotBlank() },
                    accessToken = accessToken,
                    authMethod = authMethod,
                    host = StoredAccount.DEFAULT_HOST,
                    apiBaseUrl = StoredAccount.DEFAULT_API_BASE_URL,
                    webBaseUrl = StoredAccount.DEFAULT_WEB_BASE_URL,
                    refreshToken = refreshToken?.takeIf { it.isNotBlank() },
                    accessTokenExpiresAtEpochMs = expiresInSec?.takeIf { it > 0L }?.let { clock() + it * 1_000L },
                    oauthClientId = oauthClientId?.takeIf { it.isNotBlank() },
                )
                if (previousAccountKey != null && previousAccountKey != account.accountKey) {
                    litHubRepository.clearLocalData()
                }
                preferences.commitSignedInAccount(account = account, user = user)
                pendingRestoreSignedInState = null
                _authState.value = AuthState.SignedIn(user)
                scope.launch {
                    litHubRepository.refreshAll()
                }
                AuthSession(
                    user = user,
                    host = StoredAccount.DEFAULT_HOST,
                    apiBaseUrl = StoredAccount.DEFAULT_API_BASE_URL,
                    webBaseUrl = StoredAccount.DEFAULT_WEB_BASE_URL,
                ).also { session ->
                    _signInCompletions.tryEmit(session)
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Timber.w(error, "Failed to validate GitHub access token")
                // Never wipe existing stored accounts when validating new credentials fails.
                reportAuthError(GitHubErrorFormatter.format(error), restoreStateOverride = restoreState)
            }
        }
    }

    private fun reportAuthError(
        message: String,
        restoreStateOverride: AuthState.SignedIn? = null,
    ) {
        val restoreState = restoreStateOverride
            ?: pendingRestoreSignedInState
            ?: (_authState.value as? AuthState.SignedIn)
        pendingRestoreSignedInState = null
        if (restoreState != null) {
            _authState.value = restoreState
            _secondaryAuthErrors.tryEmit(message)
        } else {
            _authState.value = AuthState.Error(message)
        }
    }

    private suspend fun validateCredentialsForEndpoint(
        apiBaseUrl: String,
        accessToken: String,
    ): GitHubUser {
        val userUrl = apiBaseUrl.trimEnd('/') + "/user"
        return apiService.getAuthenticatedUserForValidation(
            url = userUrl,
            authorization = "Bearer $accessToken",
        ).toModel()
    }

    private fun launchAccountRefresh(expectedAccountKey: String) {
        scope.launch {
            runCatching {
                val remoteUser = apiService.getAuthenticatedUser().toModel()
                sessionMutex.withLock {
                    if (preferences.activeAccountKey.value == expectedAccountKey &&
                        _authState.value is AuthState.SignedIn
                    ) {
                        preferences.setCachedUser(remoteUser)
                        _authState.value = AuthState.SignedIn(remoteUser)
                    }
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Timber.w(error, "Failed to refresh profile after account transition")
            }
            litHubRepository.refreshAll(force = true)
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
        const val KEYSTORE_UNLOCK_ERROR_MESSAGE: String =
            "Unable to unlock saved credentials right now. Please try again."
        internal const val PKCE_SESSION_TTL_MS: Long = 10L * 60L * 1_000L
        internal const val TOKEN_REFRESH_LEAD_TIME_MS: Long = 5L * 60L * 1_000L
        private const val POST_FIRST_FRAME_VALIDATION_DELAY_MS: Long = 250L
        private val PERMANENT_REFRESH_HTTP_CODES: Set<Int> = setOf(400, 401, 403, 404)
        private val PERMANENT_REFRESH_ERROR_CODES: Set<String> = setOf(
            "bad_refresh_token",
            "invalid_grant",
            "incorrect_client_credentials",
            "invalid_client",
            "access_denied",
            "unauthorized_client",
            "unverified_user_email",
            "unsupported_grant_type",
        )
    }
}

private fun StoredAccount.toPlaceholderUser(): GitHubUser = GitHubUser(
    login = login,
    name = displayName?.takeIf { it.isNotBlank() } ?: login,
    avatarUrl = avatarUrl.orEmpty(),
)

private fun GitHubUserDto.toModel(): GitHubUser = GitHubUser(
    login = login,
    name = name?.takeIf { it.isNotBlank() } ?: login,
    avatarUrl = avatarUrl,
    bio = bio.orEmpty(),
    publicRepos = publicRepos,
    followers = followers,
)
