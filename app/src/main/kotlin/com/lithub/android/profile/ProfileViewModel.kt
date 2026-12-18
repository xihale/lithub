package com.lithub.android.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.UserProfileDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val codeTheme: CodeTheme = CodeTheme.VITESSE,
    val authState: AuthState = AuthState.Restoring,
    val profileDetail: UserProfileDetail? = null,
    val recentRepos: List<RepoSummary> = emptyList(),
    val cachedRepoCount: Int = 0,
    val cachedPrCount: Int = 0,
    val unreadNotificationCount: Int = 0,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
)

private data class ProfileMetaBundle(
    val cachedRepoCount: Int,
    val cachedPrCount: Int,
    val unreadNotificationCount: Int,
    val recentRepos: List<RepoSummary>,
    val profileDetail: UserProfileDetail?,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: LitHubRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val profileDetail = MutableStateFlow<UserProfileDetail?>(null)

    init {
        viewModelScope.launch {
            authRepository.authState
                .map { state -> (state as? AuthState.SignedIn)?.user?.login }
                .distinctUntilChanged()
                .collect { login ->
                    if (login.isNullOrBlank()) {
                        profileDetail.value = null
                    } else {
                        repository.getUserProfile(login)
                            .onSuccess { detail -> profileDetail.value = detail }
                    }
                }
        }
    }

    private val recentReposFlow = combine(
        repository.observePinnedRepos(),
        repository.observeAllRepos(),
    ) { pinned, all ->
        val source = if (pinned.isNotEmpty()) pinned else all
        source.take(5)
    }

    private val metaBundleFlow = combine(
        repository.observeAllRepos().map { it.size },
        repository.observeActivePullRequests().map { it.size },
        repository.observeNotifications().map { list -> list.count { it.isUnread && !it.isDone } },
        recentReposFlow,
        profileDetail,
    ) { repos, prs, unread, recent, detail ->
        ProfileMetaBundle(
            cachedRepoCount = repos,
            cachedPrCount = prs,
            unreadNotificationCount = unread,
            recentRepos = recent,
            profileDetail = detail,
        )
    }

    private val themePrefsFlow = combine(
        repository.observeThemeMode(),
        repository.observeCodeTheme(),
    ) { themeMode, codeTheme -> themeMode to codeTheme }

    val uiState: StateFlow<ProfileUiState> = combine(
        themePrefsFlow,
        authRepository.authState,
        metaBundleFlow,
        isSyncing,
        statusMessage,
    ) { (themeMode, codeTheme), authState, meta, syncing, message ->
        ProfileUiState(
            themeMode = themeMode,
            codeTheme = codeTheme,
            authState = authState,
            profileDetail = meta.profileDetail,
            recentRepos = meta.recentRepos,
            cachedRepoCount = meta.cachedRepoCount,
            cachedPrCount = meta.cachedPrCount,
            unreadNotificationCount = meta.unreadNotificationCount,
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

    fun selectCodeTheme(theme: CodeTheme) {
        viewModelScope.launch {
            repository.setCodeTheme(theme)
        }
    }

    fun syncNow() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            val result = repository.refreshAll()
            val login = (authRepository.authState.value as? AuthState.SignedIn)?.user?.login
            if (!login.isNullOrBlank()) {
                repository.getUserProfile(login)
                    .onSuccess { detail -> profileDetail.value = detail }
            }
            isSyncing.value = false
            statusMessage.value = if (result.isSuccess) "Synced" else "Sync failed"
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            repository.clearLocalData()
            statusMessage.value = "Local cache cleared"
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
