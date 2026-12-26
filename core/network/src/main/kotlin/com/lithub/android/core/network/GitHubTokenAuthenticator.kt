package com.lithub.android.core.network

import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.TokenProvider
import com.lithub.android.core.model.TokenRefreshResult
import com.lithub.android.core.model.TokenRefresher
import dagger.Lazy
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.util.Optional
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GitHubTokenAuthenticator
    @Inject
    constructor(
        private val tokenProvider: TokenProvider,
        private val unauthorizedEventBus: UnauthorizedEventBus,
        private val endpointProvider: GitHubEndpointProvider,
        private val tokenRefresherProvider: Lazy<Optional<TokenRefresher>>,
    ) : Authenticator {
        constructor(
            tokenProvider: TokenProvider,
            unauthorizedEventBus: UnauthorizedEventBus,
            endpointProvider: GitHubEndpointProvider = GitHubEndpointProvider.Default,
            tokenRefresher: TokenRefresher? = null,
        ) : this(
            tokenProvider = tokenProvider,
            unauthorizedEventBus = unauthorizedEventBus,
            endpointProvider = endpointProvider,
            tokenRefresherProvider = Lazy { Optional.ofNullable(tokenRefresher) },
        )

        private object AuthRetryTag

        private val inFlightRefreshes = ConcurrentHashMap<String, CompletableFuture<TokenRefreshResult>>()

        override fun authenticate(
            route: Route?,
            response: Response,
        ): Request? {
            val request = response.request

            if (request.tag(CredentialProbeTag::class.java) != null ||
                request.header(GitHubAuthInterceptor.HEADER_CREDENTIAL_PROBE) == "true"
            ) {
                return null
            }

            val authHeader = request.header("Authorization")
            if (authHeader.isNullOrBlank()) {
                return null
            }

            val finalUrl = request.url
            if (!isAllowedGitHubAuthTarget(endpointProvider, scheme = finalUrl.scheme, host = finalUrl.host)) {
                return null
            }

            if (hasPriorAuthRetry(response)) {
                return null
            }

            val refresher = tokenRefresherProvider.get().orElse(null)
            if (refresher == null) {
                unauthorizedEventBus.notifyUnauthorized()
                return null
            }

            val failedToken = extractBearerToken(authHeader)
            val cachedToken = sanitizeBearerToken(tokenProvider.getCachedAccessToken())
            if (failedToken != null && cachedToken != null && cachedToken != failedToken) {
                return buildRetryRequestIfAllowed(request, cachedToken)
            }

            val outcome = refreshSingleFlight(refresher = refresher, failedToken = failedToken)
            if (outcome != TokenRefreshResult.Refreshed || request.body?.isOneShot() == true) {
                return null
            }

            val refreshedToken =
                sanitizeBearerToken(tokenProvider.getCachedAccessToken())
                    ?: sanitizeBearerToken(runBlocking { tokenProvider.getAccessToken() })
            if (refreshedToken == null || (failedToken != null && refreshedToken == failedToken)) {
                return null
            }

            return buildRetryRequestIfAllowed(request, refreshedToken)
        }

        private fun refreshSingleFlight(
            refresher: TokenRefresher,
            failedToken: String?,
        ): TokenRefreshResult {
            val key = failedToken.orEmpty()
            val newFuture = CompletableFuture<TokenRefreshResult>()
            val existing = inFlightRefreshes.putIfAbsent(key, newFuture)
            if (existing != null) {
                return try {
                    existing.get()
                } catch (_: Throwable) {
                    TokenRefreshResult.TransientFailure
                }
            }
            return try {
                val cachedAfterClaim = sanitizeBearerToken(tokenProvider.getCachedAccessToken())
                val outcome =
                    if (failedToken != null && cachedAfterClaim != null && cachedAfterClaim != failedToken) {
                        TokenRefreshResult.Refreshed
                    } else {
                        runBlocking { refresher.refreshOnUnauthorized(failedToken) }
                    }
                newFuture.complete(outcome)
                outcome
            } catch (t: Throwable) {
                newFuture.complete(TokenRefreshResult.TransientFailure)
                if (t is Error) throw t
                TokenRefreshResult.TransientFailure
            } finally {
                inFlightRefreshes.remove(key, newFuture)
            }
        }

        private fun buildRetryRequestIfAllowed(
            request: Request,
            token: String,
        ): Request? {
            if (request.body?.isOneShot() == true) {
                return null
            }
            val refreshedHeader = formatBearerHeader(token) ?: return null
            return request
                .newBuilder()
                .header("Authorization", refreshedHeader)
                .tag(AuthRetryTag::class.java, AuthRetryTag)
                .build()
        }

        private fun hasPriorAuthRetry(response: Response): Boolean {
            if (response.request.tag(AuthRetryTag::class.java) != null) {
                return true
            }
            var prior = response.priorResponse
            while (prior != null) {
                if (prior.code == 401) {
                    return true
                }
                prior = prior.priorResponse
            }
            return false
        }

        private fun extractBearerToken(header: String?): String? {
            if (header.isNullOrBlank()) return null
            val trimmed = header.trim()
            return when {
                trimmed.startsWith("Bearer ", ignoreCase = true) ->
                    trimmed.substring(7).trim().takeIf { it.isNotEmpty() }
                trimmed.startsWith("token ", ignoreCase = true) ->
                    trimmed.substring(6).trim().takeIf { it.isNotEmpty() }
                else -> null
            }
        }
    }
