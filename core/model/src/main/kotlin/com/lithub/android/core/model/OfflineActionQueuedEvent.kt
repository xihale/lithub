package com.lithub.android.core.model

/**
 * Emitted when a write mutation is persisted to the offline outbox on a transient network error,
 * allowing UI layers to surface immediate queued confirmation while preserving optimistic state.
 */
data class OfflineActionQueuedEvent(
    val actionType: String,
    val targetKey: String,
    val isTimeout: Boolean = false,
)
