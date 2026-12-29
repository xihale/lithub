package com.lithub.android.profile.settings

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.LitHubHaptics
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.onboarding.OnboardingPermissionHelper
import com.lithub.android.onboarding.OnboardingPermissionStatus

private data class NotificationPermissionController(
    val status: OnboardingPermissionStatus,
    val onRequestOrOpenSettings: () -> Unit,
)

@Composable
fun NotificationsSettingsScreen(
    state: SettingsDisplayState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
    queryPermissionStatus: (Context) -> OnboardingPermissionStatus =
        OnboardingPermissionHelper::queryNotificationStatus,
) {
    val haptics = rememberLitHubHaptics()
    val context = LocalContext.current
    val permissionController = rememberNotificationPermissionController(haptics, queryPermissionStatus)
    var alertReasonsExpanded by rememberSaveable { mutableStateOf(false) }
    var editingTimeTarget by rememberSaveable { mutableStateOf<String?>(null) }
    val alertsControlsEnabled = state.backgroundSyncEnabled && permissionController.status.notificationsGranted

    val onEnableSync = {
        haptics.toggleOn()
        callbacks.onToggleBackgroundSync(true)
    }
    val onToggleReasonsExpanded = {
        haptics.segmentTick()
        alertReasonsExpanded = !alertReasonsExpanded
    }

    SettingsSubScreenScaffold(title = stringResource(SettingsCategory.NOTIFICATIONS.titleRes), onBack = onBack) {
        item(key = "notifications-system-permission") {
            SystemNotificationsSection(
                permissionStatus = permissionController.status,
                haptics = haptics,
                onNotificationClick = permissionController.onRequestOrOpenSettings,
                onLiveUpdatesClick = { OnboardingPermissionHelper.openPromotedNotificationSettings(context) },
            )
        }
        if (!alertsControlsEnabled) {
            item(key = "notifications-gated-banner") {
                NotificationsPrerequisiteBanner(
                    notificationsGranted = permissionController.status.notificationsGranted,
                    backgroundSyncEnabled = state.backgroundSyncEnabled,
                    onAllowNotifications = permissionController.onRequestOrOpenSettings,
                    onEnableBackgroundSync = onEnableSync,
                )
            }
        }
        item(key = "notifications-working-hours") {
            WorkingHoursSection(
                workingHours = state.workingHours,
                enabled = alertsControlsEnabled,
                haptics = haptics,
                callbacks = callbacks,
                onEditTimeTarget = { editingTimeTarget = it },
            )
        }
        item(key = "notifications-alert-reasons") {
            AlertReasonsDisclosureSection(
                alertReasons = state.alertReasons,
                expanded = alertReasonsExpanded,
                enabled = alertsControlsEnabled,
                haptics = haptics,
                onToggleExpanded = onToggleReasonsExpanded,
                onToggleReason = callbacks.onToggleAlertReason,
            )
        }
    }

    editingTimeTarget?.takeIf { alertsControlsEnabled }?.let { target ->
        WorkingHoursTimePickerHost(target, state.workingHours, callbacks) { editingTimeTarget = null }
    }
}

@Composable
private fun rememberNotificationPermissionController(
    haptics: LitHubHaptics,
    queryPermissionStatus: (Context) -> OnboardingPermissionStatus,
): NotificationPermissionController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentQueryPermissionStatus by rememberUpdatedState(queryPermissionStatus)
    var permissionStatus by remember(context) { mutableStateOf(currentQueryPermissionStatus(context)) }
    var hasRequestedNotificationOnce by rememberSaveable { mutableStateOf(false) }

    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionStatus = currentQueryPermissionStatus(context)
            if (granted) {
                haptics.confirm()
                if (!permissionStatus.notificationsGranted) {
                    OnboardingPermissionHelper.openNotificationSettings(context)
                }
            } else {
                haptics.reject()
            }
        }

    DisposableEffect(lifecycleOwner, context) {
        var skipInitialResume = true
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    if (skipInitialResume) {
                        skipInitialResume = false
                    } else {
                        permissionStatus = currentQueryPermissionStatus(context)
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val onRequestOrOpen: () -> Unit = {
        haptics.segmentTick()
        requestOrOpenNotificationPermission(
            context = context,
            notificationsGranted = permissionStatus.notificationsGranted,
            hasRequestedOnce = hasRequestedNotificationOnce,
            onMarkRequested = { hasRequestedNotificationOnce = true },
            onLaunchPermissionRequest = { permission -> launcher.launch(permission) },
        )
    }
    return NotificationPermissionController(permissionStatus, onRequestOrOpen)
}

private fun requestOrOpenNotificationPermission(
    context: Context,
    notificationsGranted: Boolean,
    hasRequestedOnce: Boolean,
    onMarkRequested: () -> Unit,
    onLaunchPermissionRequest: (String) -> Unit,
) {
    if (notificationsGranted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        OnboardingPermissionHelper.openNotificationSettings(context)
        return
    }
    if (OnboardingPermissionHelper.hasRuntimeNotificationPermission(context)) {
        OnboardingPermissionHelper.openNotificationSettings(context)
        return
    }
    val activity = OnboardingPermissionHelper.findActivity(context)
    val shouldShowRationale =
        activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
    if (hasRequestedOnce && !shouldShowRationale) {
        OnboardingPermissionHelper.openNotificationSettings(context)
    } else {
        onMarkRequested()
        onLaunchPermissionRequest(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
private fun SystemNotificationsSection(
    permissionStatus: OnboardingPermissionStatus,
    haptics: LitHubHaptics,
    onNotificationClick: () -> Unit,
    onLiveUpdatesClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val allowedText = stringResource(R.string.settings_permission_status_allowed)
    val offText = stringResource(R.string.settings_permission_status_off)
    val granted = permissionStatus.notificationsGranted

    SettingsGroupLabel(title = stringResource(R.string.settings_section_notifications_permission))
    SettingsGroupCard {
        SettingsActionRow(
            icon = if (granted) LitHubIcons.NotificationsNone else LitHubIcons.NotificationsOff,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            title = stringResource(R.string.settings_notifications_permission_title),
            subtitle = stringResource(R.string.settings_notifications_permission_desc),
            onClick = onNotificationClick,
            trailing = { SystemPermissionStatusTrailing(if (granted) allowedText else offText, granted) },
        )
        AnimatedVisibility(
            visible = permissionStatus.supportsPromotedNotifications && granted,
            enter = LitHubMotion.expandEnter(),
            exit = LitHubMotion.collapseExit(),
        ) {
            val promoted = permissionStatus.promotedNotificationsGranted
            SettingsActionRow(
                icon = LitHubIcons.Sync,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                title = stringResource(R.string.settings_notifications_live_updates_title),
                subtitle = stringResource(R.string.settings_notifications_live_updates_desc),
                onClick = {
                    haptics.segmentTick()
                    onLiveUpdatesClick()
                },
                trailing = { SystemPermissionStatusTrailing(if (promoted) allowedText else offText, promoted) },
            )
        }
        AnimatedVisibility(
            visible = permissionStatus.promotedNotificationsUnavailableOnRom && granted,
            enter = LitHubMotion.expandEnter(),
            exit = LitHubMotion.collapseExit(),
        ) {
            Text(
                text = stringResource(R.string.settings_notifications_live_updates_unsupported),
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationsPrerequisiteBanner(
    notificationsGranted: Boolean,
    backgroundSyncEnabled: Boolean,
    onAllowNotifications: () -> Unit,
    onEnableBackgroundSync: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val messageRes =
        when {
            !notificationsGranted && !backgroundSyncEnabled -> R.string.settings_notifications_gated_both_off
            !notificationsGranted -> R.string.settings_notifications_gated_permission_off
            else -> R.string.settings_notifications_gated_sync_off
        }

    Spacer(modifier = Modifier.height(12.dp))
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = extended.amberContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    imageVector = LitHubIcons.ErrorOutline,
                    contentDescription = null,
                    tint = extended.amber,
                    modifier = Modifier.padding(top = 2.dp).size(18.dp),
                )
                Text(
                    text = stringResource(messageRes),
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!notificationsGranted) {
                    FilledTonalButton(onClick = onAllowNotifications) {
                        Text(text = stringResource(R.string.settings_notifications_action_allow))
                    }
                }
                if (!backgroundSyncEnabled) {
                    FilledTonalButton(onClick = onEnableBackgroundSync) {
                        Text(text = stringResource(R.string.settings_notifications_action_enable_sync))
                    }
                }
            }
        }
    }
}
