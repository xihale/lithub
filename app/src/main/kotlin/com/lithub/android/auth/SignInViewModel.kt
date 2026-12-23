package com.lithub.android.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SignInUiState(
    val authState: AuthState = AuthState.SignedOut,
    val configuredClientId: String = "",
    val statusMessage: String? = null,
    val isSubmitting: Boolean = false,
    val error: GitHubError? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class SignInViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)
    private val isSubmitting = MutableStateFlow(false)
    private val errorState = MutableStateFlow<Pair<GitHubError?, String?>>(null to null)

    init {
        viewModelScope.launch {
            authRepository.secondaryAuthErrors.collect { message ->
                if (errorState.value.first == null) {
                    errorState.value = null to message
                }
            }
        }
        viewModelScope.launch {
            authRepository.signInCompletions.collect {
                errorState.value = null to null
            }
        }
    }

    val uiState: StateFlow<SignInUiState> = combine(
        authRepository.authState,
        authRepository.configuredClientId,
        statusMessage,
        isSubmitting,
        errorState,
    ) { authState, clientId, message, submitting, (typedError, rawError) ->
        SignInUiState(
            authState = authState,
            configuredClientId = clientId,
            statusMessage = message,
            isSubmitting = submitting,
            error = typedError,
            errorMessage = rawError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SignInUiState(authState = authRepository.authState.value),
    )

    fun startDeviceFlow(clientIdOverride: String? = null) {
        viewModelScope.launch {
            errorState.value = null to null
            authRepository.startDeviceFlow(clientIdOverride).onFailure { error ->
                errorState.value = GitHubErrorFormatter.classify(error) to null
            }
        }
    }

    fun cancelDeviceFlow() {
        errorState.value = null to null
        isSubmitting.value = false
        authRepository.cancelDeviceFlow()
    }

    fun launchPkceAuth(
        clientIdOverride: String? = null,
        onUriReady: (String) -> Unit,
    ) {
        viewModelScope.launch {
            errorState.value = null to null
            val uri = authRepository.buildPkceAuthUri(clientIdOverride)
            if (uri != null) {
                onUriReady(uri)
            }
        }
    }

    fun signInWithPersonalAccessToken(token: String) {
        viewModelScope.launch {
            errorState.value = null to null
            isSubmitting.value = true
            try {
                authRepository.signInWithPersonalAccessToken(token).onFailure { error ->
                    errorState.value = GitHubErrorFormatter.classify(error) to null
                }
            } finally {
                isSubmitting.value = false
            }
        }
    }

    fun signInWithEnterprisePat(host: String, token: String) {
        viewModelScope.launch {
            errorState.value = null to null
            isSubmitting.value = true
            try {
                authRepository.signInWithEnterprisePat(host = host, token = token).onFailure { error ->
                    errorState.value = GitHubErrorFormatter.classify(error) to null
                }
            } finally {
                isSubmitting.value = false
            }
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

    fun showMessage(message: String) {
        statusMessage.value = message
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun clearError() {
        errorState.value = null to null
    }
}
