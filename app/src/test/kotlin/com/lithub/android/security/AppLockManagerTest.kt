package com.lithub.android.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockManagerTest {

    @Test
    fun `freshly constructed manager starts in Loading rather than Unlocked before initial config loads`() {
        val manager = AppLockManager(elapsedRealtimeProvider = { 1_000L })

        assertEquals(
            "Cold start must stay in Loading before onConfigChanged runs",
            AppLockState.Loading,
            manager.lockState.value,
        )

        // Calling unlock before initial config loads must not bypass cold-start locking
        manager.unlock()
        assertEquals(AppLockState.Loading, manager.lockState.value)

        // Foregrounding before initial config loads must not transition out of Loading
        manager.onProcessForegrounded()
        assertEquals(AppLockState.Loading, manager.lockState.value)

        // Once initial config loads with lock enabled, manager transitions directly to Locked
        manager.onConfigChanged(enabled = true, timeoutSeconds = 60)
        assertEquals(AppLockState.Locked, manager.lockState.value)
        assertTrue(manager.isLocked.value)

        // Unlocking after config loads transitions to Unlocked
        manager.unlock()
        assertEquals(AppLockState.Unlocked, manager.lockState.value)
        assertFalse(manager.isLocked.value)
    }

    @Test
    fun `freshly constructed manager transitions from Loading to Unlocked when biometric lock is disabled`() {
        val manager = AppLockManager(elapsedRealtimeProvider = { 1_000L })

        assertEquals(AppLockState.Loading, manager.lockState.value)

        manager.onConfigChanged(enabled = false, timeoutSeconds = 60)
        assertEquals(AppLockState.Unlocked, manager.lockState.value)
        assertFalse(manager.isLocked.value)
    }

    @Test
    fun `cold start locks when biometric lock is enabled and survives until unlocked`() {
        var nowMs = 1_000L
        val manager = AppLockManager(elapsedRealtimeProvider = { nowMs })

        manager.onConfigChanged(enabled = true, timeoutSeconds = 60)
        assertTrue("Cold start with biometric lock enabled must lock immediately", manager.isLocked.value)

        // Foreground callback before unlock must not bypass the lock
        manager.onProcessForegrounded()
        assertTrue(manager.isLocked.value)

        manager.unlock()
        assertFalse(manager.isLocked.value)
    }

    @Test
    fun `cold start remains unlocked when biometric lock is disabled and enabling in-session does not lock immediately`() {
        var nowMs = 1_000L
        val manager = AppLockManager(elapsedRealtimeProvider = { nowMs })

        manager.onConfigChanged(enabled = false, timeoutSeconds = 60)
        assertFalse(manager.isLocked.value)

        // User enables biometric lock inside Settings while app is open
        manager.onConfigChanged(enabled = true, timeoutSeconds = 30)
        assertFalse(manager.isLocked.value)

        // Backgrounding for >= timeout locks on next foreground
        manager.onProcessBackgrounded()
        nowMs += 30_000L
        manager.onProcessForegrounded()
        assertTrue(manager.isLocked.value)
    }

    @Test
    fun `background timeout gates relock accurately`() {
        var nowMs = 10_000L
        val manager = AppLockManager(elapsedRealtimeProvider = { nowMs })

        manager.onConfigChanged(enabled = true, timeoutSeconds = 60)
        manager.unlock()
        assertFalse(manager.isLocked.value)

        // Short background (< 60s) stays unlocked
        manager.onProcessBackgrounded()
        nowMs += 59_000L
        manager.onProcessForegrounded()
        assertFalse(manager.isLocked.value)

        // Long background (>= 60s) relocks
        manager.onProcessBackgrounded()
        nowMs += 60_000L
        manager.onProcessForegrounded()
        assertTrue(manager.isLocked.value)
    }

    @Test
    fun `disabling biometric lock immediately unlocks and clears background timestamp`() {
        var nowMs = 5_000L
        val manager = AppLockManager(elapsedRealtimeProvider = { nowMs })

        manager.onConfigChanged(enabled = true, timeoutSeconds = 0)
        assertTrue(manager.isLocked.value)

        manager.onProcessBackgrounded()
        manager.onConfigChanged(enabled = false, timeoutSeconds = 0)
        assertFalse(manager.isLocked.value)

        nowMs += 120_000L
        manager.onProcessForegrounded()
        assertFalse(manager.isLocked.value)
    }
}
