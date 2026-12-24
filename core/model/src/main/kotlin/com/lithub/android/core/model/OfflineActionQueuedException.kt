package com.lithub.android.core.model

/**
 * Signals that a write mutation could not complete immediately due to a transient
 * network failure and has been safely persisted to the offline outbox for automatic replay.
 */
class OfflineActionQueuedException(
    val actionType: String,
    val isTimeout: Boolean = false,
    message: String = "Queued for offline sync",
) : Exception(message)
