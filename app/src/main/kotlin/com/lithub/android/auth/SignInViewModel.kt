package com.lithub.android.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.model.AuthState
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
)

@HiltViewModel
class SignInViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SignInUiState> = combine(
        authRepository.authState,
        authRepository.configuredClientId,
        statusMessage,
    ) { authState, clientId, message ->
        SignInUiState(
            authState = authState,
            configuredClientId = clientId,
            statusMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SignInUiState(authState = authRepository.authState.value),
    )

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

    fun signInWithEnterprisePat(host: String, token: String) {
        viewModelScope.launch {
            authRepository.signInWithEnterprisePat(host = host, token = token)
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
}
