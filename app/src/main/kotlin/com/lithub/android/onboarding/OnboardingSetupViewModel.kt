package com.lithub.android.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.worker.LitHubSyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val backgroundSyncEnabled: Boolean = false,
    val backgroundSyncIntervalMinutes: Int = LitHubSyncScheduler.DEFAULT_INTERVAL_MINUTES,
    val biometricLockEnabled: Boolean = false,
    val isSaving: Boolean = false,
)

@HiltViewModel
class OnboardingSetupViewModel @Inject constructor(
    private val userPreferences: UserPreferencesDataStore,
    private val syncScheduler: LitHubSyncScheduler,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val interval = runCatching { userPreferences.getBackgroundSyncIntervalMinutes() }
                .getOrDefault(LitHubSyncScheduler.DEFAULT_INTERVAL_MINUTES)
            _uiState.update { current ->
                current.copy(backgroundSyncIntervalMinutes = normalizeInterval(interval))
            }
        }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        _uiState.update { it.copy(backgroundSyncEnabled = enabled) }
    }

    fun setBackgroundSyncIntervalMinutes(minutes: Int) {
        _uiState.update { it.copy(backgroundSyncIntervalMinutes = normalizeInterval(minutes)) }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        _uiState.update { it.copy(biometricLockEnabled = enabled) }
    }

    fun completeSetup(supportsBiometricLock: Boolean) {
        if (_uiState.value.isSaving) return
        val snapshot = _uiState.value
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                userPreferences.setBackgroundSyncEnabled(snapshot.backgroundSyncEnabled)
                userPreferences.setBackgroundSyncIntervalMinutes(snapshot.backgroundSyncIntervalMinutes)
                if (supportsBiometricLock) {
                    userPreferences.setBiometricLockEnabled(snapshot.biometricLockEnabled)
                }
                if (snapshot.backgroundSyncEnabled) {
                    syncScheduler.schedulePeriodicSync(
                        intervalMinutes = snapshot.backgroundSyncIntervalMinutes,
                        replaceExisting = true,
                    )
                } else {
                    syncScheduler.cancelPeriodicSync()
                }
                userPreferences.setOnboardingCompleted(true)
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun skipSetup() {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                userPreferences.setBackgroundSyncEnabled(false)
                userPreferences.setBiometricLockEnabled(false)
                syncScheduler.cancelPeriodicSync()
                userPreferences.setOnboardingCompleted(true)
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    private fun normalizeInterval(minutes: Int): Int = when {
        minutes <= 15 -> 15
        minutes >= 60 -> 60
        else -> 30
    }
}
