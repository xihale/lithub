package com.lithub.android.security

import androidx.biometric.BiometricManager
import com.lithub.android.core.designsystem.component.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockOverlayTest {
    @Test
    fun `BIOMETRIC_SUCCESS launches prompt with strong biometric and device credential authenticators`() {
        var authenticatedWith: Int? = null
        var succeeded = false
        var errorMessage: UiText? = null

        launchBiometricPrompt(
            canAuthenticate = { BiometricManager.BIOMETRIC_SUCCESS },
            authenticate = { authenticators -> authenticatedWith = authenticators },
            onSuccess = { succeeded = true },
            onError = { errorMessage = it },
        )

        assertEquals(ALLOWED_AUTHENTICATORS, authenticatedWith)
        assertFalse(succeeded)
        assertNull(errorMessage)
    }

    @Test
    fun `transient hardware, security update, unsupported, and unknown errors fail closed without device credential`() {
        val failClosedStatuses =
            listOf(
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
                BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED,
                BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED,
                BiometricManager.BIOMETRIC_STATUS_UNKNOWN,
                999,
            )

        for (status in failClosedStatuses) {
            for (deviceCredentialStatus in listOf(
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
                BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED,
                BiometricManager.BIOMETRIC_STATUS_UNKNOWN,
            )) {
                var authenticatedWith: Int? = null
                var succeeded = false
                var errorMessage: UiText? = null

                launchBiometricPrompt(
                    canAuthenticate = { authenticators ->
                        if (authenticators == DEVICE_CREDENTIAL_AUTHENTICATOR) {
                            deviceCredentialStatus
                        } else {
                            status
                        }
                    },
                    authenticate = { authenticators -> authenticatedWith = authenticators },
                    onSuccess = { succeeded = true },
                    onError = { errorMessage = it },
                )

                assertNull(
                    "Status $status should not launch auth when device credential returns " +
                        "$deviceCredentialStatus",
                    authenticatedWith,
                )
                assertFalse("Status $status must fail closed and never call onSuccess()", succeeded)
                assertNotNull("Status $status must report a retryable error message", errorMessage)
                assertTrue(
                    "Error message for status $status must be a localized resource",
                    errorMessage is UiText.StringResource,
                )
            }
        }
    }

    @Test
    fun `hardware, security update, unsupported, and unknown errors fall back to device credential when available`() {
        val fallbackStatuses =
            listOf(
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
                BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED,
                BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED,
                BiometricManager.BIOMETRIC_STATUS_UNKNOWN,
            )

        for (status in fallbackStatuses) {
            var authenticatedWith: Int? = null
            var succeeded = false
            var errorMessage: UiText? = null

            launchBiometricPrompt(
                canAuthenticate = { authenticators ->
                    if (authenticators == DEVICE_CREDENTIAL_AUTHENTICATOR) {
                        BiometricManager.BIOMETRIC_SUCCESS
                    } else {
                        status
                    }
                },
                authenticate = { authenticators -> authenticatedWith = authenticators },
                onSuccess = { succeeded = true },
                onError = { errorMessage = it },
            )

            assertEquals(
                "Status $status should fall back to DEVICE_CREDENTIAL when available",
                DEVICE_CREDENTIAL_AUTHENTICATOR,
                authenticatedWith,
            )
            assertFalse("Fallback to device credential must not bypass auth", succeeded)
            assertNull("Fallback to device credential should not report error", errorMessage)
        }
    }

    @Test
    fun `NONE_ENROLLED and NO_HARDWARE bypass only when DEVICE_CREDENTIAL also reports NONE_ENROLLED`() {
        for (status in listOf(
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
        )) {
            var authenticatedWith: Int? = null
            var succeeded = false
            var errorMessage: UiText? = null

            launchBiometricPrompt(
                canAuthenticate = { authenticators ->
                    if (authenticators == DEVICE_CREDENTIAL_AUTHENTICATOR) {
                        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
                    } else {
                        status
                    }
                },
                authenticate = { authenticators -> authenticatedWith = authenticators },
                onSuccess = { succeeded = true },
                onError = { errorMessage = it },
            )

            assertNull(authenticatedWith)
            assertTrue("Status $status with no device credentials enrolled should bypass to avoid lockout", succeeded)
            assertNull(errorMessage)
        }
    }

    @Test
    fun `NONE_ENROLLED and NO_HARDWARE fall back to device credential when enrolled and fail closed on error`() {
        for (status in listOf(
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
        )) {
            // Device credential available -> authenticate with DEVICE_CREDENTIAL
            var authenticatedWith: Int? = null
            var succeeded = false
            var errorMessage: UiText? = null

            launchBiometricPrompt(
                canAuthenticate = { authenticators ->
                    if (authenticators == DEVICE_CREDENTIAL_AUTHENTICATOR) {
                        BiometricManager.BIOMETRIC_SUCCESS
                    } else {
                        status
                    }
                },
                authenticate = { authenticators -> authenticatedWith = authenticators },
                onSuccess = { succeeded = true },
                onError = { errorMessage = it },
            )

            assertEquals(DEVICE_CREDENTIAL_AUTHENTICATOR, authenticatedWith)
            assertFalse(succeeded)
            assertNull(errorMessage)

            // Device credential returns error -> fail closed
            authenticatedWith = null
            succeeded = false
            errorMessage = null

            launchBiometricPrompt(
                canAuthenticate = { authenticators ->
                    if (authenticators == DEVICE_CREDENTIAL_AUTHENTICATOR) {
                        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE
                    } else {
                        status
                    }
                },
                authenticate = { authenticators -> authenticatedWith = authenticators },
                onSuccess = { succeeded = true },
                onError = { errorMessage = it },
            )

            assertNull(authenticatedWith)
            assertFalse(succeeded)
            assertNotNull(errorMessage)
        }
    }
}
