package com.lithub.android.core.network

import java.util.concurrent.ConcurrentHashMap

internal class DohEndpointHealthTracker(
    private val failureThreshold: Int = DohGitHubDns.ENDPOINT_FAILURE_THRESHOLD,
    private val cooldownMs: Long = DohGitHubDns.ENDPOINT_COOLDOWN_MS,
) {
    private data class EndpointHealthState(
        val consecutiveFailures: Int = 0,
        val cooldownUntilMs: Long = 0L,
    )

    private val states = ConcurrentHashMap<String, EndpointHealthState>()

    fun selectActiveEndpoints(
        configuredEndpoints: List<String>,
        nowMs: Long,
    ): List<String> {
        if (configuredEndpoints.isEmpty()) return emptyList()
        val active = configuredEndpoints.filterNot { isInCooldown(it, nowMs) }
        return active.ifEmpty { configuredEndpoints }
    }

    fun recordSuccess(endpoint: String) {
        states.remove(endpoint)
    }

    fun recordFailure(
        endpoint: String,
        nowMs: Long,
    ) {
        states.compute(endpoint) { _, existing ->
            val newFailures = (existing?.consecutiveFailures ?: 0) + 1
            if (newFailures >= failureThreshold) {
                EndpointHealthState(
                    consecutiveFailures = newFailures,
                    cooldownUntilMs = nowMs + cooldownMs,
                )
            } else {
                EndpointHealthState(
                    consecutiveFailures = newFailures,
                    cooldownUntilMs = existing?.cooldownUntilMs?.takeIf { it > nowMs } ?: 0L,
                )
            }
        }
    }

    fun clear() {
        states.clear()
    }

    private fun isInCooldown(
        endpoint: String,
        nowMs: Long,
    ): Boolean {
        val state = states[endpoint] ?: return false
        return state.cooldownUntilMs > 0L && nowMs < state.cooldownUntilMs
    }
}
