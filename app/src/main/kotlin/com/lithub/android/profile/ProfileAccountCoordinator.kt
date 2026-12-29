package com.lithub.android.profile

import com.lithub.android.R
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.notification.LitHubLiveUpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

internal data class AccountBundle(
    val authState: AuthState,
    val signedInUser: GitHubUser?,
    val accounts: List<StoredAccount>,
    val activeAccountLogin: String?,
    val activeAccountKey: String?,
    val activeHost: String,
    val activeApiBaseUrl: String,
)

internal interface AccountPreferencesSource {
    val cachedUserFlow: Flow<GitHubUser?>
    val accounts: StateFlow<List<StoredAccount>>
    val activeAccountLogin: StateFlow<String?>
    val activeAccountKey: StateFlow<String?>
    val host: String
    val apiBaseUrl: String
}

internal open class DataStoreAccountPreferencesSource(
    protected val userPreferences: UserPreferencesDataStore,
) : AccountPreferencesSource {
    override val cachedUserFlow: Flow<GitHubUser?> get() = userPreferences.cachedUserFlow
    override val accounts: StateFlow<List<StoredAccount>> get() = userPreferences.accounts
    override val activeAccountLogin: StateFlow<String?> get() = userPreferences.activeAccountLogin
    override val activeAccountKey: StateFlow<String?> get() = userPreferences.activeAccountKey
    override val host: String get() = userPreferences.host
    override val apiBaseUrl: String get() = userPreferences.apiBaseUrl
}

internal class ProfileAccountCoordinator(
    private val repository: LitHubRepository,
    private val authRepository: AuthRepository,
    private val accountPrefs: AccountPreferencesSource,
    private val liveUpdateManager: LitHubLiveUpdateManager?,
    private val scope: CoroutineScope,
    private val updateWidgets: suspend () -> Unit,
    private val onStatusMessage: (UiText) -> Unit,
) {
    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    val accountBundleFlow: Flow<AccountBundle> =
        combine(
            authRepository.authState,
            accountPrefs.cachedUserFlow,
            accountPrefs.accounts,
            accountPrefs.activeAccountLogin,
            accountPrefs.activeAccountKey,
        ) { authState, cachedUser, accounts, activeLogin, activeKey ->
            val effectiveUser =
                if (authState is AuthState.SignedIn) {
                    cachedUser?.takeIf { it.login.equals(authState.user.login, ignoreCase = true) }
                        ?: authState.user
                } else {
                    null
                }
            val activeAccount =
                accounts.firstOrNull { account ->
                    if (!activeKey.isNullOrBlank()) {
                        account.accountKey == activeKey
                    } else {
                        account.login.equals(activeLogin ?: effectiveUser?.login, ignoreCase = true)
                    }
                }
            AccountBundle(
                authState = authState,
                signedInUser = effectiveUser,
                accounts = accounts,
                activeAccountLogin = activeAccount?.login ?: activeLogin ?: effectiveUser?.login,
                activeAccountKey = activeKey ?: activeAccount?.accountKey,
                activeHost = activeAccount?.host?.takeIf { it.isNotBlank() } ?: accountPrefs.host,
                activeApiBaseUrl = activeAccount?.apiBaseUrl?.takeIf { it.isNotBlank() } ?: accountPrefs.apiBaseUrl,
            )
        }

    fun syncNow(
        onDuringRefreshAll: (suspend () -> Unit)? = null,
        onAfterRefreshAll: suspend () -> Unit = {},
    ) {
        if (_isSyncing.value) return
        scope.launch {
            _isSyncing.value = true
            try {
                liveUpdateManager?.showSyncProgress(
                    stepLabelRes = R.string.live_update_sync_step_fetching,
                    progress = 25,
                )
                val result =
                    coroutineScope {
                        val refreshDeferred =
                            async {
                                try {
                                    repository.refreshAll()
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (t: Throwable) {
                                    Result.failure(t)
                                }
                            }
                        if (onDuringRefreshAll != null) {
                            launch {
                                onDuringRefreshAll()
                            }
                        }
                        refreshDeferred.await()
                    }
                onAfterRefreshAll()
                updateWidgets()
                liveUpdateManager?.showSyncProgress(
                    stepLabelRes =
                        if (result.isSuccess) {
                            R.string.live_update_sync_step_up_to_date
                        } else {
                            R.string.live_update_sync_step_error
                        },
                    progress = 100,
                    isCompleted = true,
                    isSuccess = result.isSuccess,
                )
                onStatusMessage(
                    if (result.isSuccess) {
                        UiText.StringResource(R.string.profile_account_synced)
                    } else {
                        UiText.StringResource(R.string.profile_account_sync_failed)
                    },
                )
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun switchAccount(
        login: String,
        host: String? = null,
        onBeforeWidgetUpdate: suspend (switchedLogin: String) -> Unit = {},
        onSwitched: () -> Unit = {},
    ) {
        val targetKey =
            host
                ?.takeIf { it.isNotBlank() }
                ?.let { "${StoredAccount.normalizeHostKey(it)}/${login.trim().lowercase()}" }
        val currentKey = accountPrefs.activeAccountKey.value
        if (targetKey != null && targetKey == currentKey) return
        if (targetKey == null && login.equals(accountPrefs.activeAccountLogin.value, ignoreCase = true)) return

        scope.launch {
            _isSyncing.value = true
            try {
                val switched = authRepository.switchAccount(login = login, host = host)
                if (switched) {
                    onBeforeWidgetUpdate(login)
                    updateWidgets()
                    onStatusMessage(UiText.StringResource(R.string.profile_account_switched, login))
                    onSwitched()
                } else {
                    onStatusMessage(switchAccountFailureMessage(login))
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun removeAccount(
        login: String,
        host: String? = null,
        onSignedOutAfterRemoval: suspend () -> Unit = {},
        onSwitchedAfterRemoval: suspend (nextActiveLogin: String) -> Unit = {},
        onRemoved: () -> Unit = {},
    ) {
        scope.launch {
            val previousActiveKey = accountPrefs.activeAccountKey.value
            val removed = authRepository.removeAccount(login = login, host = host)
            if (!removed) {
                onStatusMessage(removeAccountFailureMessage(login))
                return@launch
            }

            val nextActiveKey = accountPrefs.activeAccountKey.value
            val nextActiveLogin = accountPrefs.activeAccountLogin.value
            when {
                nextActiveKey == null -> {
                    onSignedOutAfterRemoval()
                    updateWidgets()
                }
                nextActiveKey != previousActiveKey && !nextActiveLogin.isNullOrBlank() -> {
                    _isSyncing.value = true
                    try {
                        onSwitchedAfterRemoval(nextActiveLogin)
                        updateWidgets()
                    } finally {
                        _isSyncing.value = false
                    }
                    onStatusMessage(UiText.StringResource(R.string.profile_account_switched, nextActiveLogin))
                }
                else -> {
                    onStatusMessage(UiText.StringResource(R.string.profile_account_removed, login))
                }
            }
            onRemoved()
        }
    }

    companion object {
        fun switchAccountFailureMessage(login: String): UiText =
            UiText.StringResource(R.string.profile_account_switch_failed, login)

        fun removeAccountFailureMessage(login: String): UiText =
            UiText.StringResource(R.string.profile_account_remove_failed, login)
    }
}
