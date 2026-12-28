package com.lithub.android.core.designsystem.component

import android.content.Context
import androidx.compose.runtime.Composable
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter

private val SIMPLE_GITHUB_ERROR_RES: Map<GitHubError, Int> =
    mapOf(
        GitHubError.NoInternet to R.string.designsystem_error_no_internet,
        GitHubError.Timeout to R.string.designsystem_error_timeout,
        GitHubError.SslError to R.string.designsystem_error_ssl,
        GitHubError.NetworkError to R.string.designsystem_error_network,
        GitHubError.SessionExpired to R.string.designsystem_error_session_expired,
        GitHubError.RateLimited to R.string.designsystem_error_rate_limited,
        GitHubError.Forbidden to R.string.designsystem_error_forbidden,
        GitHubError.NotFound to R.string.designsystem_error_not_found,
        GitHubError.ValidationFailed to R.string.designsystem_error_validation_failed,
        GitHubError.ServerUnavailable to R.string.designsystem_error_server_unavailable,
        GitHubError.MissingOAuthClientId to R.string.designsystem_error_missing_oauth_client_id,
        GitHubError.OAuthStateMismatch to R.string.designsystem_error_oauth_state_mismatch,
        GitHubError.Unknown to R.string.designsystem_error_unknown,
    )

/**
 * Converts a typed [GitHubError] into a locale-aware [UiText].
 */
fun GitHubError.toUiText(): UiText =
    when (this) {
        is GitHubError.OAuthOrgRestricted -> {
            val org = orgName
            if (!org.isNullOrBlank()) {
                UiText.StringResource(R.string.designsystem_error_oauth_org_restricted_named, org)
            } else {
                UiText.StringResource(R.string.designsystem_error_oauth_org_restricted_generic)
            }
        }
        is GitHubError.CustomMessage -> UiText.DynamicString(message)
        else ->
            UiText.StringResource(
                SIMPLE_GITHUB_ERROR_RES[this] ?: R.string.designsystem_error_unknown,
            )
    }

/**
 * Resolves a typed [GitHubError] into a localized string in Compose UI.
 * Re-evaluates automatically whenever the active app locale changes.
 */
@Composable
fun GitHubError.asString(): String = toUiText().asString()

/**
 * Resolves a typed [GitHubError] into a localized string using an Android [Context]
 * (e.g., for snackbar coroutines or non-composable callbacks).
 */
fun GitHubError.resolve(context: Context): String = toUiText().resolve(context)

/**
 * Convenience helper to classify a [Throwable] and immediately resolve it to a localized string.
 */
fun Throwable?.toLocalizedErrorMessage(context: Context): String = GitHubErrorFormatter.classify(this).resolve(context)
