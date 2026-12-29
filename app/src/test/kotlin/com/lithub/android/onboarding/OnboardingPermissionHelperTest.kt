package com.lithub.android.onboarding

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OnboardingPermissionHelperTest {
    private class CountingSystemServiceContext(
        base: Context,
    ) : ContextWrapper(base) {
        var notificationServiceLookups = 0
        var powerServiceLookups = 0
        var biometricServiceLookups = 0
        var keyguardServiceLookups = 0
        var packageManagerLookups = 0

        override fun getApplicationContext(): Context = this

        override fun getSystemService(name: String): Any? {
            when (name) {
                NOTIFICATION_SERVICE -> notificationServiceLookups++
                POWER_SERVICE -> powerServiceLookups++
                BIOMETRIC_SERVICE -> biometricServiceLookups++
                KEYGUARD_SERVICE -> keyguardServiceLookups++
            }
            return super.getSystemService(name)
        }

        override fun getPackageManager(): PackageManager {
            packageManagerLookups++
            return super.getPackageManager()
        }
    }

    @Test
    fun queryNotificationStatus_checksNotificationsOnlyWithoutPowerOrBiometricServices() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val countingContext = CountingSystemServiceContext(app)

        val status = OnboardingPermissionHelper.queryNotificationStatus(countingContext)

        assertTrue(status.notificationsGranted)
        assertFalse(status.ignoringBatteryOptimizations)
        assertFalse(status.supportsBiometricLock)
        assertEquals(1, countingContext.notificationServiceLookups)
        assertEquals(0, countingContext.powerServiceLookups)
        assertEquals(0, countingContext.biometricServiceLookups)
        assertEquals(0, countingContext.keyguardServiceLookups)
        assertEquals(0, countingContext.packageManagerLookups)
    }

    @Test
    fun queryStatus_preservesFullOnboardingSnapshotIncludingBatteryAndBiometric() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val countingContext = CountingSystemServiceContext(app)

        val status = OnboardingPermissionHelper.queryStatus(countingContext)

        assertTrue(status.notificationsGranted)
        assertEquals(1, countingContext.notificationServiceLookups)
        assertEquals(1, countingContext.powerServiceLookups)
        assertTrue(
            "Expected BiometricManager to query biometric/keyguard/package services",
            countingContext.biometricServiceLookups > 0 ||
                countingContext.keyguardServiceLookups > 0 ||
                countingContext.packageManagerLookups > 0,
        )
    }

    @Test
    fun isIgnoringBatteryOptimizations_queriesOnlyPowerService() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val countingContext = CountingSystemServiceContext(app)

        OnboardingPermissionHelper.isIgnoringBatteryOptimizations(countingContext)

        assertEquals(1, countingContext.powerServiceLookups)
        assertEquals(0, countingContext.notificationServiceLookups)
        assertEquals(0, countingContext.biometricServiceLookups)
        assertEquals(0, countingContext.keyguardServiceLookups)
        assertEquals(0, countingContext.packageManagerLookups)
    }
}
