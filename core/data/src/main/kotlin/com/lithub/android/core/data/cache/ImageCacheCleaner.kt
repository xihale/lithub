package com.lithub.android.core.data.cache

/**
 * Optional hook bound by the app module to clear Coil's image memory & disk cache
 * whenever user cache is cleared (sign-out, account switch, or manual cache purge).
 */
interface ImageCacheCleaner {
    suspend fun clear()

    suspend fun currentSizeBytes(): Long = 0L
}
