package com.lithub.android.core.data

/**
 * Triggers a network-constrained immediate background sync when an offline mutation
 * is enqueued in the outbox, so replay runs as soon as connectivity returns.
 */
interface OfflineSyncTrigger {
    fun triggerImmediateSync()
}
