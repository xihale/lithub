package com.lithub.android.auth

import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.model.AuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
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
class SignInViewModel @VisibleForTesting internal constructor(
    private val authRepository: AuthRepository,
    private val customScope: CoroutineScope?,
) : ViewModel() {

    @Inject
    constructor(
        authRepository: AuthRepository,
    ) : this(
        authRepository = authRepository,
        customScope = null,
    )

    private val scope: CoroutineScope
        get() = customScope ?: viewModelScope

    private val statusMessage = MutableStateFlow<String?>(null)

    init {
        scope.launch {
            authRepository.authMessages.collect { message ->
                if (authRepository.authState.value !is AuthState.Error) {
                    statusMessage.value = message
                }
            }
        }
    }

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
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SignInUiState(authState = authRepository.authState.value),
    )

    fun startDeviceFlow(clientIdOverride: String? = null) {
        scope.launch {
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
        scope.launch {
            statusMessage.value = null
            val uri = authRepository.buildPkceAuthUri(clientIdOverride)
            if (uri != null) {
                onUriReady(uri)
            } else if (authRepository.authState.value !is AuthState.Error && statusMessage.value == null) {
                statusMessage.value = "Unable to start GitHub sign-in. Please try again."
            }
        }
    }

    fun signInWithPersonalAccessToken(token: String) {
        scope.launch {
            authRepository.signInWithPersonalAccessToken(token)
        }
    }

    fun signInWithEnterprisePat(host: String, token: String) {
        scope.launch {
            authRepository.signInWithEnterprisePat(host = host, token = token)
        }
    }

    fun saveCustomClientId(
        clientId: String,
        onSaved: (() -> Unit)? = null,
    ) {
        scope.launch {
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
