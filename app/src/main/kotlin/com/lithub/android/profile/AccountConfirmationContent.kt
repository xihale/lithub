package com.lithub.android.profile

import android.content.Context
import com.lithub.android.R

data class AccountConfirmationContent(
    val title: String,
    val message: String,
    val confirmLabel: String,
)

fun accountRemovalConfirmationContent(
    context: Context,
    login: String,
    isActive: Boolean,
    totalAccountCount: Int,
): AccountConfirmationContent {
    val handle = "@$login"
    return when {
        totalAccountCount <= 1 ->
            AccountConfirmationContent(
                title = context.getString(R.string.account_confirm_sign_out_title_with_handle, handle),
                message = context.getString(R.string.account_confirm_remove_last_message, handle),
                confirmLabel = context.getString(R.string.account_confirm_sign_out_action),
            )

        isActive ->
            AccountConfirmationContent(
                title = context.getString(R.string.account_confirm_remove_title, handle),
                message = context.getString(R.string.account_confirm_remove_active_message, handle),
                confirmLabel = context.getString(R.string.account_confirm_remove_action),
            )

        else ->
            AccountConfirmationContent(
                title = context.getString(R.string.account_confirm_remove_title, handle),
                message = context.getString(R.string.account_confirm_remove_inactive_message, handle),
                confirmLabel = context.getString(R.string.account_confirm_remove_action),
            )
    }
}

fun signOutConfirmationContent(
    context: Context,
    activeAccountLogin: String?,
    totalAccountCount: Int,
): AccountConfirmationContent {
    val handle = activeAccountLogin?.takeIf { it.isNotBlank() }?.let { "@$it" }
    val title =
        if (handle != null) {
            context.getString(R.string.account_confirm_sign_out_title_with_handle, handle)
        } else {
            context.getString(R.string.account_confirm_sign_out_title)
        }
    val message =
        if (totalAccountCount > 1) {
            if (handle != null) {
                context.getString(R.string.account_confirm_sign_out_multi_with_handle_message, handle)
            } else {
                context.getString(R.string.account_confirm_sign_out_multi_message)
            }
        } else {
            if (handle != null) {
                context.getString(R.string.account_confirm_sign_out_single_with_handle_message, handle)
            } else {
                context.getString(R.string.account_confirm_sign_out_single_message)
            }
        }
    return AccountConfirmationContent(
        title = title,
        message = message,
        confirmLabel = context.getString(R.string.account_confirm_sign_out_action),
    )
}
