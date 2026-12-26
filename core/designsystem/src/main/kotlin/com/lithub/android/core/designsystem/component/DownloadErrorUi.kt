package com.lithub.android.core.designsystem.component

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.model.DownloadErrorReason

/**
 * Resolves a typed [DownloadErrorReason] into a short localized string in Compose UI.
 */
@Composable
fun DownloadErrorReason.asString(): String =
    when (this) {
        DownloadErrorReason.NETWORK_UNAVAILABLE ->
            stringResource(
                R.string.designsystem_download_error_network_unavailable,
            )
        DownloadErrorReason.TIMEOUT -> stringResource(R.string.designsystem_download_error_timeout)
        DownloadErrorReason.SERVER_ERROR -> stringResource(R.string.designsystem_download_error_server_error)
        DownloadErrorReason.CHECKSUM_MISMATCH -> stringResource(R.string.designsystem_download_error_checksum_mismatch)
        DownloadErrorReason.INSECURE_URL -> stringResource(R.string.designsystem_download_error_insecure_url)
        DownloadErrorReason.STORAGE_ERROR -> stringResource(R.string.designsystem_download_error_storage_error)
        DownloadErrorReason.UNKNOWN -> stringResource(R.string.designsystem_download_error_unknown)
    }

/**
 * Resolves a typed [DownloadErrorReason] into a short localized string using an Android [Context]
 * (e.g., for notifications or snackbars).
 */
fun DownloadErrorReason.resolve(context: Context): String =
    when (this) {
        DownloadErrorReason.NETWORK_UNAVAILABLE ->
            context.getString(
                R.string.designsystem_download_error_network_unavailable,
            )
        DownloadErrorReason.TIMEOUT -> context.getString(R.string.designsystem_download_error_timeout)
        DownloadErrorReason.SERVER_ERROR -> context.getString(R.string.designsystem_download_error_server_error)
        DownloadErrorReason.CHECKSUM_MISMATCH ->
            context.getString(
                R.string.designsystem_download_error_checksum_mismatch,
            )
        DownloadErrorReason.INSECURE_URL -> context.getString(R.string.designsystem_download_error_insecure_url)
        DownloadErrorReason.STORAGE_ERROR -> context.getString(R.string.designsystem_download_error_storage_error)
        DownloadErrorReason.UNKNOWN -> context.getString(R.string.designsystem_download_error_unknown)
    }
