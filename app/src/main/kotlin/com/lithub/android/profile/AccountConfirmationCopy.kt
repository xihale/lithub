package com.lithub.android.profile

data class AccountConfirmationContent(
    val title: String,
    val message: String,
    val confirmLabel: String,
)

fun accountRemovalConfirmationContent(
    login: String,
    isActive: Boolean,
    totalAccountCount: Int,
): AccountConfirmationContent {
    val handle = "@$login"
    return when {
        totalAccountCount <= 1 -> AccountConfirmationContent(
            title = "Sign out of $handle?",
            message = "Removing $handle will sign you out of LitHub completely. " +
                "You'll need to sign in again to access this account.",
            confirmLabel = "Sign out",
        )

        isActive -> AccountConfirmationContent(
            title = "Remove $handle?",
            message = "Removing $handle will delete its saved credentials and " +
                "switch to another signed-in account.",
            confirmLabel = "Remove",
        )

        else -> AccountConfirmationContent(
            title = "Remove $handle?",
            message = "Removing $handle will delete its saved credentials from this device. " +
                "Your active session will remain signed in.",
            confirmLabel = "Remove",
        )
    }
}

fun signOutConfirmationContent(
    activeAccountLogin: String?,
    totalAccountCount: Int,
): AccountConfirmationContent {
    val handle = activeAccountLogin?.takeIf { it.isNotBlank() }?.let { "@$it" }
    val title = if (handle != null) "Sign out of $handle?" else "Sign out?"
    val message = if (totalAccountCount > 1) {
        if (handle != null) {
            "Signing out of $handle will remove its saved credentials and " +
                "switch to another signed-in account."
        } else {
            "Signing out will remove the active account's saved credentials and " +
                "switch to another signed-in account."
        }
    } else {
        if (handle != null) {
            "Signing out of $handle will sign you out of LitHub completely. " +
                "You'll need to sign in again to access this account."
        } else {
            "Signing out will sign you out of LitHub completely. " +
                "You'll need to sign in again to continue."
        }
    }
    return AccountConfirmationContent(
        title = title,
        message = message,
        confirmLabel = "Sign out",
    )
}
