package com.lithub.android.security

import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.lithub.android.core.database.UserPreferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Process-scoped biometric app lock state machine.
 *
 * Hoisted out of `MainActivity` so lock state survives Activity recreation/rotation
 * and locks on cold start whenever `biometricLockEnabled` is active.
 */
@Singleton
class AppLockManager private constructor(
    private val userPreferencesDataStore: UserPreferencesDataStore?,
    private val elapsedRealtimeProvider: () -> Long,
) : DefaultLifecycleObserver {

    @Inject
    constructor(
        userPreferencesDataStore: UserPreferencesDataStore,
    ) : this(
        userPreferencesDataStore = userPreferencesDataStore,
        elapsedRealtimeProvider = { SystemClock.elapsedRealtime() },
    )

    internal constructor(
        elapsedRealtimeProvider: () -> Long,
    ) : this(
        userPreferencesDataStore = null,
        elapsedRealtimeProvider = elapsedRealtimeProvider,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lifecycleAttached = AtomicBoolean(false)
    private val prefsObserverStarted = AtomicBoolean(false)

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var biometricLockEnabled: Boolean = false
    private var lockTimeoutSeconds: Int = DEFAULT_TIMEOUT_SECONDS
    private var hasLoadedInitialConfig: Boolean = false
    private var hasUnlockedThisSession: Boolean = false
    private var lastBackgroundedElapsedMs: Long? = null

    /**
     * Must be called on the main thread (e.g., from `Application.onCreate` / `MainActivity.onCreate`).
     * Safe to invoke multiple times.
     */
    fun attachToProcessLifecycle() {
        startPreferenceObserverIfNeeded()
        if (lifecycleAttached.compareAndSet(false, true)) {
            ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        }
    }

    private fun startPreferenceObserverIfNeeded() {
        val prefs = userPreferencesDataStore ?: return
        if (!prefsObserverStarted.compareAndSet(false, true)) return
        scope.launch {
            combine(
                prefs.biometricLockEnabled,
                prefs.biometricLockTimeoutSeconds,
            ) { enabled, timeoutSeconds ->
                enabled to timeoutSeconds
            }.distinctUntilChanged().collect { (enabled, timeoutSeconds) ->
                onConfigChanged(enabled = enabled, timeoutSeconds = timeoutSeconds)
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        onProcessForegrounded()
    }

    override fun onStop(owner: LifecycleOwner) {
        onProcessBackgrounded()
    }

    @Synchronized
    internal fun onConfigChanged(enabled: Boolean, timeoutSeconds: Int) {
        val isInitialLoad = !hasLoadedInitialConfig
        hasLoadedInitialConfig = true
        biometricLockEnabled = enabled
        lockTimeoutSeconds = timeoutSeconds.coerceAtLeast(0)

        if (!enabled) {
            _isLocked.value = false
            lastBackgroundedElapsedMs = null
        } else if (isInitialLoad && !hasUnlockedThisSession) {
            // Cold start with biometric lock enabled: require unlock immediately.
            _isLocked.value = true
        }
    }

    @Synchronized
    internal fun onProcessBackgrounded() {
        if (biometricLockEnabled) {
            lastBackgroundedElapsedMs = elapsedRealtimeProvider()
        }
    }

    @Synchronized
    internal fun onProcessForegrounded() {
        val backgroundedAt = lastBackgroundedElapsedMs
        lastBackgroundedElapsedMs = null
        if (!biometricLockEnabled) return

        if (backgroundedAt != null) {
            val elapsedSeconds = (elapsedRealtimeProvider() - backgroundedAt).coerceAtLeast(0L) / 1000L
            if (elapsedSeconds >= lockTimeoutSeconds.toLong()) {
                _isLocked.value = true
            }
        } else if (hasLoadedInitialConfig && !hasUnlockedThisSession) {
            _isLocked.value = true
        }
    }

    @Synchronized
    fun unlock() {
        hasUnlockedThisSession = true
        lastBackgroundedElapsedMs = null
        _isLocked.value = false
    }

    private companion object {
        private const val DEFAULT_TIMEOUT_SECONDS = 60
    }
}
