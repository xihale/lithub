package com.lithub.android.auth

import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubErrorFormatter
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
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class SignInViewModel
@VisibleForTesting
internal constructor(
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
    private val isSubmitting = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    init {
        scope.launch {
            authRepository.secondaryAuthErrors.collect { message ->
                errorMessage.value = message
            }
        }
        scope.launch {
            authRepository.signInCompletions.collect {
                errorMessage.value = null
            }
        }
    }

    val uiState: StateFlow<SignInUiState> =
        combine(
            authRepository.authState,
            authRepository.configuredClientId,
            statusMessage,
            isSubmitting,
            errorMessage,
        ) { authState, clientId, message, submitting, error ->
            SignInUiState(
                authState = authState,
                configuredClientId = clientId,
                statusMessage = message,
                isSubmitting = submitting,
                errorMessage = error,
            )
        }.stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SignInUiState(authState = authRepository.authState.value),
        )

    fun startDeviceFlow(clientIdOverride: String? = null) {
        scope.launch {
            errorMessage.value = null
            authRepository.startDeviceFlow(clientIdOverride).onFailure { error ->
                errorMessage.value = GitHubErrorFormatter.format(error)
            }
        }
    }

    fun cancelDeviceFlow() {
        errorMessage.value = null
        isSubmitting.value = false
        authRepository.cancelDeviceFlow()
    }

    fun launchPkceAuth(clientIdOverride: String? = null, onUriReady: (String) -> Unit) {
        scope.launch {
            errorMessage.value = null
            statusMessage.value = null
            val uri = authRepository.buildPkceAuthUri(clientIdOverride)
            if (uri != null) {
                onUriReady(uri)
            } else if (
                authRepository.authState.value !is AuthState.Error &&
                errorMessage.value == null &&
                statusMessage.value == null
            ) {
                statusMessage.value = "Unable to start GitHub sign-in. Please try again."
            }
        }
    }

    fun signInWithPersonalAccessToken(token: String) {
        scope.launch {
            errorMessage.value = null
            isSubmitting.value = true
            try {
                authRepository.signInWithPersonalAccessToken(token).onFailure { error ->
                    errorMessage.value = GitHubErrorFormatter.format(error)
                }
            } finally {
                isSubmitting.value = false
            }
        }
    }

    fun signInWithEnterprisePat(host: String, token: String) {
        scope.launch {
            errorMessage.value = null
            isSubmitting.value = true
            try {
                authRepository.signInWithEnterprisePat(host = host, token = token).onFailure { error ->
                    errorMessage.value = GitHubErrorFormatter.format(error)
                }
            } finally {
                isSubmitting.value = false
            }
        }
    }

    fun saveCustomClientId(clientId: String, onSaved: (() -> Unit)? = null) {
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

    fun clearError() {
        errorMessage.value = null
    }
}
