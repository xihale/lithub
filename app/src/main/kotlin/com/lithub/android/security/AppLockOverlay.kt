package com.lithub.android.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubLiveRegionText
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme

internal const val ALLOWED_AUTHENTICATORS =
    BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL

internal const val DEVICE_CREDENTIAL_AUTHENTICATOR =
    BiometricManager.Authenticators.DEVICE_CREDENTIAL

@Composable
fun AppLockOverlay(
    activity: FragmentActivity,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var errorMessage by remember { mutableStateOf<UiText?>(null) }

    val promptUnlock =
        remember(activity, onUnlocked) {
            {
                errorMessage = null
                launchBiometricPrompt(
                    activity = activity,
                    onSuccess = onUnlocked,
                    onError = { message -> errorMessage = message },
                )
            }
        }

    // Prevent back button from bypassing the lock screen
    LitHubBackHandler(enabled = true) {}

    LaunchedEffect(Unit) {
        promptUnlock()
    }

    AppLockOverlayContent(
        errorMessage = errorMessage,
        onUnlockClick = promptUnlock,
        modifier = modifier,
    )
}

@Composable
internal fun AppLockOverlayContent(
    errorMessage: UiText?,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppLockOverlayCard(
                errorMessage = errorMessage,
                onUnlockClick = onUnlockClick,
            )
        }
    }
}

@Composable
private fun AppLockOverlayCard(
    errorMessage: UiText?,
    onUnlockClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier = Modifier.widthIn(max = 320.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(0.dp),
            color = extended.cardSurface,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = LitHubIcons.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.applock_title),
            style =
                MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        LitHubLiveRegionText(
            text = errorMessage?.asString() ?: stringResource(R.string.applock_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color =
                if (errorMessage != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(28.dp))
        AppLockUnlockButton(onClick = onUnlockClick)
    }
}

@Composable
private fun AppLockUnlockButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(48.dp),
        shape = RoundedCornerShape(0.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
    ) {
        Text(
            text = stringResource(R.string.applock_unlock),
            style =
                MaterialTheme.typography.titleSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
        )
    }
}

internal sealed interface BiometricAuthAction {
    data class Authenticate(
        val allowedAuthenticators: Int,
    ) : BiometricAuthAction

    data class FailClosed(
        val message: UiText,
    ) : BiometricAuthAction

    data object BypassNoCredentialsEnrolled : BiometricAuthAction
}

internal fun resolveBiometricAuthAction(canAuthenticate: (Int) -> Int): BiometricAuthAction =
    when (canAuthenticate(ALLOWED_AUTHENTICATORS)) {
        BiometricManager.BIOMETRIC_SUCCESS -> {
            BiometricAuthAction.Authenticate(ALLOWED_AUTHENTICATORS)
        }

        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
            when (canAuthenticate(DEVICE_CREDENTIAL_AUTHENTICATOR)) {
                BiometricManager.BIOMETRIC_SUCCESS -> {
                    BiometricAuthAction.Authenticate(DEVICE_CREDENTIAL_AUTHENTICATOR)
                }
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                    // Neither biometrics nor device lock screen credentials are enrolled;
                    // avoid permanently locking out users who disabled their device lock screen.
                    BiometricAuthAction.BypassNoCredentialsEnrolled
                }
                else -> {
                    BiometricAuthAction.FailClosed(
                        UiText.StringResource(R.string.applock_error_verify_credentials),
                    )
                }
            }
        }

        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
            when (canAuthenticate(DEVICE_CREDENTIAL_AUTHENTICATOR)) {
                BiometricManager.BIOMETRIC_SUCCESS -> {
                    BiometricAuthAction.Authenticate(DEVICE_CREDENTIAL_AUTHENTICATOR)
                }
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                    // Device has no biometric hardware and no device lock screen credentials enrolled.
                    BiometricAuthAction.BypassNoCredentialsEnrolled
                }
                else -> {
                    BiometricAuthAction.FailClosed(
                        UiText.StringResource(R.string.applock_error_verify_credentials),
                    )
                }
            }
        }

        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
            fallbackToDeviceCredentialOrFailClosed(
                canAuthenticate = canAuthenticate,
                errorMessage = UiText.StringResource(R.string.applock_error_hw_unavailable),
            )
        }

        BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> {
            fallbackToDeviceCredentialOrFailClosed(
                canAuthenticate = canAuthenticate,
                errorMessage = UiText.StringResource(R.string.applock_error_security_update_required),
            )
        }

        BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> {
            fallbackToDeviceCredentialOrFailClosed(
                canAuthenticate = canAuthenticate,
                errorMessage = UiText.StringResource(R.string.applock_error_unsupported),
            )
        }

        BiometricManager.BIOMETRIC_STATUS_UNKNOWN -> {
            fallbackToDeviceCredentialOrFailClosed(
                canAuthenticate = canAuthenticate,
                errorMessage = UiText.StringResource(R.string.applock_error_status_unknown),
            )
        }

        else -> {
            fallbackToDeviceCredentialOrFailClosed(
                canAuthenticate = canAuthenticate,
                errorMessage = UiText.StringResource(R.string.applock_error_unavailable),
            )
        }
    }

private fun fallbackToDeviceCredentialOrFailClosed(
    canAuthenticate: (Int) -> Int,
    errorMessage: UiText,
): BiometricAuthAction =
    if (canAuthenticate(DEVICE_CREDENTIAL_AUTHENTICATOR) == BiometricManager.BIOMETRIC_SUCCESS) {
        BiometricAuthAction.Authenticate(DEVICE_CREDENTIAL_AUTHENTICATOR)
    } else {
        BiometricAuthAction.FailClosed(errorMessage)
    }

internal fun launchBiometricPrompt(
    canAuthenticate: (Int) -> Int,
    authenticate: (Int) -> Unit,
    onSuccess: () -> Unit,
    onError: (UiText) -> Unit,
) {
    when (val action = resolveBiometricAuthAction(canAuthenticate)) {
        is BiometricAuthAction.Authenticate -> authenticate(action.allowedAuthenticators)
        is BiometricAuthAction.FailClosed -> onError(action.message)
        BiometricAuthAction.BypassNoCredentialsEnrolled -> onSuccess()
    }
}

fun launchBiometricPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (UiText) -> Unit,
) {
    val biometricManager = BiometricManager.from(activity)
    launchBiometricPrompt(
        canAuthenticate = biometricManager::canAuthenticate,
        authenticate = { allowedAuthenticators ->
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt =
                BiometricPrompt(
                    activity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            onSuccess()
                        }

                        override fun onAuthenticationError(
                            errorCode: Int,
                            errString: CharSequence,
                        ) {
                            val message =
                                when (errorCode) {
                                    BiometricPrompt.ERROR_USER_CANCELED,
                                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                                    BiometricPrompt.ERROR_CANCELED,
                                    -> UiText.StringResource(R.string.applock_error_canceled)
                                    else -> {
                                        val raw = errString.toString()
                                        if (raw.isNotBlank()) {
                                            UiText.DynamicString(raw)
                                        } else {
                                            UiText.StringResource(R.string.applock_error_failed)
                                        }
                                    }
                                }
                            onError(message)
                        }

                        override fun onAuthenticationFailed() {
                            onError(UiText.StringResource(R.string.applock_error_not_recognized))
                        }
                    },
                )
            val promptInfo =
                BiometricPrompt.PromptInfo
                    .Builder()
                    .setTitle(activity.getString(R.string.applock_prompt_title))
                    .setSubtitle(activity.getString(R.string.applock_prompt_subtitle))
                    .setAllowedAuthenticators(allowedAuthenticators)
                    .build()
            prompt.authenticate(promptInfo)
        },
        onSuccess = onSuccess,
        onError = onError,
    )
}
