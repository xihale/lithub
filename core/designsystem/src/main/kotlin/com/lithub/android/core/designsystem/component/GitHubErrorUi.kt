package com.lithub.android.core.designsystem.component

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter

/**
 * Resolves a typed [GitHubError] into a localized string in Compose UI.
 * Re-evaluates automatically whenever the active app locale changes.
 */
@Composable
fun GitHubError.asString(): String =
    when (this) {
        GitHubError.NoInternet -> stringResource(R.string.designsystem_error_no_internet)
        GitHubError.Timeout -> stringResource(R.string.designsystem_error_timeout)
        GitHubError.SslError -> stringResource(R.string.designsystem_error_ssl)
        GitHubError.NetworkError -> stringResource(R.string.designsystem_error_network)
        GitHubError.SessionExpired -> stringResource(R.string.designsystem_error_session_expired)
        GitHubError.RateLimited -> stringResource(R.string.designsystem_error_rate_limited)
        GitHubError.Forbidden -> stringResource(R.string.designsystem_error_forbidden)
        GitHubError.NotFound -> stringResource(R.string.designsystem_error_not_found)
        GitHubError.ValidationFailed -> stringResource(R.string.designsystem_error_validation_failed)
        GitHubError.ServerUnavailable -> stringResource(R.string.designsystem_error_server_unavailable)
        is GitHubError.OAuthOrgRestricted -> {
            val org = orgName
            if (!org.isNullOrBlank()) {
                stringResource(R.string.designsystem_error_oauth_org_restricted_named, org)
            } else {
                stringResource(R.string.designsystem_error_oauth_org_restricted_generic)
            }
        }
        GitHubError.MissingOAuthClientId -> stringResource(R.string.designsystem_error_missing_oauth_client_id)
        GitHubError.OAuthStateMismatch -> stringResource(R.string.designsystem_error_oauth_state_mismatch)
        is GitHubError.CustomMessage -> message
        GitHubError.Unknown -> stringResource(R.string.designsystem_error_unknown)
    }

/**
 * Resolves a typed [GitHubError] into a localized string using an Android [Context]
 * (e.g., for snackbar coroutines or non-composable callbacks).
 */
fun GitHubError.resolve(context: Context): String =
    when (this) {
        GitHubError.NoInternet -> context.getString(R.string.designsystem_error_no_internet)
        GitHubError.Timeout -> context.getString(R.string.designsystem_error_timeout)
        GitHubError.SslError -> context.getString(R.string.designsystem_error_ssl)
        GitHubError.NetworkError -> context.getString(R.string.designsystem_error_network)
        GitHubError.SessionExpired -> context.getString(R.string.designsystem_error_session_expired)
        GitHubError.RateLimited -> context.getString(R.string.designsystem_error_rate_limited)
        GitHubError.Forbidden -> context.getString(R.string.designsystem_error_forbidden)
        GitHubError.NotFound -> context.getString(R.string.designsystem_error_not_found)
        GitHubError.ValidationFailed -> context.getString(R.string.designsystem_error_validation_failed)
        GitHubError.ServerUnavailable -> context.getString(R.string.designsystem_error_server_unavailable)
        is GitHubError.OAuthOrgRestricted -> {
            val org = orgName
            if (!org.isNullOrBlank()) {
                context.getString(R.string.designsystem_error_oauth_org_restricted_named, org)
            } else {
                context.getString(R.string.designsystem_error_oauth_org_restricted_generic)
            }
        }
        GitHubError.MissingOAuthClientId -> context.getString(R.string.designsystem_error_missing_oauth_client_id)
        GitHubError.OAuthStateMismatch -> context.getString(R.string.designsystem_error_oauth_state_mismatch)
        is GitHubError.CustomMessage -> message
        GitHubError.Unknown -> context.getString(R.string.designsystem_error_unknown)
    }

/**
 * Convenience helper to classify a [Throwable] and immediately resolve it to a localized string.
 */
fun Throwable?.toLocalizedErrorMessage(context: Context): String = GitHubErrorFormatter.classify(this).resolve(context)
