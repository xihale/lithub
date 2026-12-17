package com.lithub.android.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val authState: AuthState = AuthState.SignedOut,
    val configuredClientId: String = "",
    val cachedRepoCount: Int = 0,
    val cachedPrCount: Int = 0,
    val unreadNotificationCount: Int = 0,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: LitHubRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    private val cacheCountsFlow = combine(
        repository.observeAllRepos().map { it.size },
        repository.observeActivePullRequests().map { it.size },
        repository.observeNotifications().map { list -> list.count { it.isUnread && !it.isDone } },
    ) { repos, prs, unread ->
        Triple(repos, prs, unread)
    }

    private val authInfoFlow = combine(
        authRepository.authState,
        authRepository.configuredClientId,
    ) { authState, clientId ->
        authState to clientId
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        repository.observeThemeMode(),
        authInfoFlow,
        cacheCountsFlow,
        isSyncing,
        statusMessage,
    ) { themeMode, (authState, clientId), counts, syncing, message ->
        ProfileUiState(
            themeMode = themeMode,
            authState = authState,
            configuredClientId = clientId,
            cachedRepoCount = counts.first,
            cachedPrCount = counts.second,
            unreadNotificationCount = counts.third,
            isSyncing = syncing,
            statusMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun startDeviceFlow(clientIdOverride: String? = null) {
        viewModelScope.launch {
            authRepository.startDeviceFlow(clientIdOverride)
        }
    }

    fun cancelDeviceFlow() {
        authRepository.cancelDeviceFlow()
    }

    fun launchPkceAuth(
        clientIdOverride: String? = null,
        onUriReady: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val uri = authRepository.buildPkceAuthUri(clientIdOverride)
            if (uri != null) {
                onUriReady(uri)
            }
        }
    }

    fun signInWithPersonalAccessToken(token: String) {
        viewModelScope.launch {
            authRepository.signInWithPersonalAccessToken(token)
        }
    }

    fun saveCustomClientId(
        clientId: String,
        onSaved: (() -> Unit)? = null,
    ) {
        viewModelScope.launch {
            authRepository.saveCustomClientId(clientId)
            onSaved?.invoke()
        }
    }

    fun syncNow() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            val result = repository.refreshAll()
            isSyncing.value = false
            statusMessage.value = if (result.isSuccess) {
                "Synced with GitHub"
            } else {
                "Offline Room cache active — sign in to sync live data"
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            statusMessage.value = "Signed out — using offline cache"
        }
    }

    fun showMessage(message: String) {
        statusMessage.value = message
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
