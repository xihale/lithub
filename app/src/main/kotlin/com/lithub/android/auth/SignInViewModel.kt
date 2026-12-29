package com.lithub.android.auth

import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubError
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
    val statusMessage: UiText? = null,
    val isSubmitting: Boolean = false,
    val error: GitHubError? = null,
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

        private val statusMessage = MutableStateFlow<UiText?>(null)
        private val isSubmitting = MutableStateFlow(false)
        private val uiError = MutableStateFlow<GitHubError?>(null)
        private val errorMessage = MutableStateFlow<String?>(null)

        init {
            scope.launch {
                authRepository.secondaryAuthGitHubErrors.collect { typedError ->
                    uiError.value = typedError
                    errorMessage.value = null
                }
            }
            scope.launch {
                authRepository.secondaryAuthErrors.collect { message ->
                    if (uiError.value == null) {
                        errorMessage.value = message
                    }
                }
            }
            scope.launch {
                authRepository.signInCompletions.collect {
                    uiError.value = null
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
                combine(uiError, errorMessage) { typedError, message -> typedError to message },
            ) { authState, clientId, message, submitting, (typedError, fallbackMessage) ->
                SignInUiState(
                    authState = authState,
                    configuredClientId = clientId,
                    statusMessage = message,
                    isSubmitting = submitting,
                    error = typedError,
                    errorMessage = fallbackMessage,
                )
            }.stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = SignInUiState(authState = authRepository.authState.value),
            )

        fun startDeviceFlow(clientIdOverride: String? = null) {
            scope.launch {
                uiError.value = null
                errorMessage.value = null
                authRepository.startDeviceFlow(clientIdOverride).fold(
                    onSuccess = {},
                    onFailure = { error ->
                        uiError.value = GitHubErrorFormatter.classify(error)
                    },
                )
            }
        }

        fun cancelDeviceFlow() {
            uiError.value = null
            errorMessage.value = null
            isSubmitting.value = false
            authRepository.cancelDeviceFlow()
        }

        fun launchPkceAuth(
            clientIdOverride: String? = null,
            onUriReady: (String) -> Unit,
        ) {
            scope.launch {
                uiError.value = null
                errorMessage.value = null
                statusMessage.value = null
                val uri = authRepository.buildPkceAuthUri(clientIdOverride)
                if (uri != null) {
                    onUriReady(uri)
                } else if (
                    authRepository.authState.value !is AuthState.Error &&
                    uiError.value == null &&
                    errorMessage.value == null &&
                    statusMessage.value == null
                ) {
                    statusMessage.value =
                        UiText.StringResource(
                            com.lithub.android.core.designsystem.R.string.designsystem_error_auth_start_failed,
                        )
                }
            }
        }

        fun signInWithPersonalAccessToken(token: String) {
            scope.launch {
                uiError.value = null
                errorMessage.value = null
                isSubmitting.value = true
                try {
                    authRepository.signInWithPersonalAccessToken(token).fold(
                        onSuccess = {},
                        onFailure = { error ->
                            uiError.value = GitHubErrorFormatter.classify(error)
                        },
                    )
                } finally {
                    isSubmitting.value = false
                }
            }
        }

        fun signInWithEnterprisePat(
            host: String,
            token: String,
        ) {
            scope.launch {
                uiError.value = null
                errorMessage.value = null
                isSubmitting.value = true
                try {
                    authRepository.signInWithEnterprisePat(host = host, token = token).fold(
                        onSuccess = {},
                        onFailure = { error ->
                            uiError.value = GitHubErrorFormatter.classify(error)
                        },
                    )
                } finally {
                    isSubmitting.value = false
                }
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
            statusMessage.value = UiText.DynamicString(message)
        }

        fun clearStatusMessage() {
            statusMessage.value = null
        }

        fun clearError() {
            uiError.value = null
            errorMessage.value = null
        }
    }
