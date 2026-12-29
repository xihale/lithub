package com.lithub.android.onboarding

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import androidx.core.net.toUri

/**
 * Snapshot of current system-level permission and capability states shown on onboarding.
 */
data class OnboardingPermissionStatus(
    val notificationsGranted: Boolean = false,
    val supportsPromotedNotifications: Boolean = false,
    val promotedNotificationsGranted: Boolean = false,
    val promotedNotificationsUnavailableOnRom: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false,
    val supportsBiometricLock: Boolean = false,
)

/**
 * Centralizes Android API-level checks and Settings intents for first-launch permission setup.
 */
object OnboardingPermissionHelper {
    private const val BIOMETRIC_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun queryNotificationStatus(context: Context): OnboardingPermissionStatus {
        val promotedGranted = canPostPromotedNotifications(context)
        val hasPromotedSettings = !promotedGranted && hasPromotedNotificationSettingsScreen(context)
        val isAndroid16Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA
        return OnboardingPermissionStatus(
            notificationsGranted = areNotificationsEffectivelyEnabled(context),
            supportsPromotedNotifications = isAndroid16Plus && (promotedGranted || hasPromotedSettings),
            promotedNotificationsGranted = promotedGranted,
            promotedNotificationsUnavailableOnRom = isAndroid16Plus && !promotedGranted && !hasPromotedSettings,
        )
    }

    fun queryStatus(context: Context): OnboardingPermissionStatus =
        queryNotificationStatus(context).copy(
            ignoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
            supportsBiometricLock = canUseBiometricLock(context),
        )

    fun hasPromotedNotificationSettingsScreen(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        val intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        return runCatching {
            intent.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
    }

    fun hasRuntimeNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun areNotificationsEffectivelyEnabled(context: Context): Boolean {
        if (!hasRuntimeNotificationPermission(context)) return false
        val nm =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false
        return nm.areNotificationsEnabled()
    }

    fun canPostPromotedNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        val nm =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false
        return nm.canPostPromotedNotifications()
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm =
            context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun canUseBiometricLock(context: Context): Boolean =
        runCatching {
            BiometricManager
                .from(context)
                .canAuthenticate(BIOMETRIC_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)

    fun openNotificationSettings(context: Context): Boolean {
        val appNotificationIntent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        if (launchIntent(context, appNotificationIntent)) return true
        return openAppDetailsSettings(context)
    }

    fun openPromotedNotificationSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && hasPromotedNotificationSettingsScreen(context)) {
            val promotionIntent =
                Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            if (launchIntent(context, promotionIntent)) return true
        }
        return openNotificationSettings(context)
    }

    @SuppressLint("BatteryLife")
    fun requestIgnoreBatteryOptimizations(context: Context): Boolean {
        val requestIntent =
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = "package:${context.packageName}".toUri()
            }
        if (launchIntent(context, requestIntent)) return true
        val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        if (launchIntent(context, listIntent)) return true
        return openAppDetailsSettings(context)
    }

    fun openBatteryOptimizationSettings(context: Context): Boolean {
        val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        if (launchIntent(context, listIntent)) return true
        return openAppDetailsSettings(context)
    }

    fun openAppDetailsSettings(context: Context): Boolean {
        val detailsIntent =
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        return launchIntent(context, detailsIntent)
    }

    fun findActivity(context: Context): ComponentActivity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is ComponentActivity) return current
            current = current.baseContext
        }
        return null
    }

    private fun launchIntent(
        context: Context,
        intent: Intent,
    ): Boolean =
        try {
            val targetIntent =
                if (context is ComponentActivity) {
                    intent
                } else {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            context.startActivity(targetIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
}
