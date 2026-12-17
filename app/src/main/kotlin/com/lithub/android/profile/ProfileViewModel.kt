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
    val authState: AuthState = AuthState.Restoring,
    val cachedRepoCount: Int = 0,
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
        repository.observeNotifications().map { list -> list.count { it.isUnread && !it.isDone } },
    ) { repos, unread ->
        repos to unread
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        repository.observeThemeMode(),
        authRepository.authState,
        cacheCountsFlow,
        isSyncing,
        statusMessage,
    ) { themeMode, authState, (repos, unread), syncing, message ->
        ProfileUiState(
            themeMode = themeMode,
            authState = authState,
            cachedRepoCount = repos,
            unreadNotificationCount = unread,
            isSyncing = syncing,
            statusMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(authState = authRepository.authState.value),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun syncNow() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            val result = repository.refreshAll()
            isSyncing.value = false
            statusMessage.value = if (result.isSuccess) "Synced" else "Sync failed"
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
