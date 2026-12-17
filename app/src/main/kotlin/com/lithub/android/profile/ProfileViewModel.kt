package com.lithub.android.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.UserPreferencesDataStore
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
    val isSignedIn: Boolean = false,
    val cachedRepoCount: Int = 0,
    val cachedPrCount: Int = 0,
    val unreadNotificationCount: Int = 0,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: LitHubRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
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

    val uiState: StateFlow<ProfileUiState> = combine(
        repository.observeThemeMode(),
        preferencesDataStore.accessTokenFlow.map { !it.isNullOrBlank() },
        cacheCountsFlow,
        isSyncing,
        statusMessage,
    ) { themeMode, signedIn, counts, syncing, message ->
        ProfileUiState(
            themeMode = themeMode,
            isSignedIn = signedIn,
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

    fun syncNow() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            val result = repository.syncWithGitHub()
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
            preferencesDataStore.setAccessToken(null)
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
