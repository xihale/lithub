package com.lithub.android.profile.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubHaptics
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.WorkingHoursConfig
import com.lithub.android.worker.LitHubSyncWorker
import java.time.DayOfWeek

@Composable
internal fun WorkingHoursSection(
    workingHours: WorkingHoursConfig,
    enabled: Boolean,
    haptics: LitHubHaptics,
    callbacks: SettingsCallbacks,
    onEditTimeTarget: (String) -> Unit,
) {
    val startText = WorkingHoursConfig.formatMinuteOfDay(workingHours.startMinuteOfDay)
    val endText = WorkingHoursConfig.formatMinuteOfDay(workingHours.endMinuteOfDay)
    val subtitle =
        if (!workingHours.enabled) {
            stringResource(R.string.settings_working_hours_desc)
        } else if (workingHours.activeDays.isEmpty()) {
            stringResource(R.string.settings_working_hours_days_empty)
        } else {
            "${formatActiveDaysSummary(workingHours.activeDays)} · $startText–$endText"
        }

    SettingsGroupLabel(title = stringResource(R.string.settings_section_working_hours))
    SettingsGroupCard {
        SettingsToggleRow(
            icon = LitHubIcons.Schedule,
            title = stringResource(R.string.settings_working_hours_title),
            subtitle = subtitle,
            checked = workingHours.enabled,
            enabled = enabled,
            onCheckedChange = { checked ->
                if (checked) haptics.toggleOn() else haptics.toggleOff()
                callbacks.onToggleWorkingHoursEnabled(checked)
            },
        )
        AnimatedVisibility(
            visible = workingHours.enabled,
            enter = LitHubMotion.expandEnter(),
            exit = LitHubMotion.collapseExit(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                WorkingHoursDaysSelector(
                    activeDays = workingHours.activeDays,
                    enabled = enabled,
                    haptics = haptics,
                    onToggleDay = callbacks.onToggleWorkingHoursDay,
                )
                WorkingHoursScheduleAndPolicyRows(
                    workingHours = workingHours,
                    startText = startText,
                    endText = endText,
                    enabled = enabled,
                    haptics = haptics,
                    callbacks = callbacks,
                    onEditTimeTarget = onEditTimeTarget,
                )
            }
        }
    }
}

@Composable
private fun WorkingHoursDaysSelector(
    activeDays: Set<DayOfWeek>,
    enabled: Boolean,
    haptics: LitHubHaptics,
    onToggleDay: (DayOfWeek) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_working_hours_days_label),
            style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.Medium),
            color = extended.textTertiary,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WorkingHoursConfig.ORDERED_DAYS.forEach { day ->
                val selected = day in activeDays
                WorkingHoursDayChip(
                    label = dayOfWeekShortLabel(day),
                    selected = selected,
                    enabled = enabled,
                    onClick = {
                        if (selected) haptics.toggleOff() else haptics.toggleOn()
                        onToggleDay(day)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (activeDays.isEmpty()) {
            Text(
                text = stringResource(R.string.settings_working_hours_days_empty),
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
            )
        }
    }
}

@Composable
private fun WorkingHoursScheduleAndPolicyRows(
    workingHours: WorkingHoursConfig,
    startText: String,
    endText: String,
    enabled: Boolean,
    haptics: LitHubHaptics,
    callbacks: SettingsCallbacks,
    onEditTimeTarget: (String) -> Unit,
) {
    val timeStyle = LitHubMetaTextStyle.tabularNumbers().copy(fontWeight = FontWeight.SemiBold)
    SettingsActionRow(
        icon = LitHubIcons.Schedule,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        title = stringResource(R.string.settings_working_hours_start_title),
        enabled = enabled,
        onClick = { onEditTimeTarget("start") },
        trailing = { Text(text = startText, style = timeStyle, color = MaterialTheme.colorScheme.primary) },
    )
    SettingsActionRow(
        icon = LitHubIcons.Schedule,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        title = stringResource(R.string.settings_working_hours_end_title),
        enabled = enabled,
        onClick = { onEditTimeTarget("end") },
        trailing = { Text(text = endText, style = timeStyle, color = MaterialTheme.colorScheme.primary) },
    )
    SettingsToggleRow(
        icon = LitHubIcons.Inbox,
        title = stringResource(R.string.settings_working_hours_deferred_digest_title),
        subtitle = stringResource(R.string.settings_working_hours_deferred_digest_desc),
        checked = workingHours.deferredDigestEnabled,
        enabled = enabled,
        onCheckedChange = { checked ->
            if (checked) haptics.toggleOn() else haptics.toggleOff()
            callbacks.onToggleDeferredDigest(checked)
        },
    )
    SettingsToggleRow(
        icon = LitHubIcons.NotificationsNone,
        title = stringResource(R.string.settings_working_hours_security_bypass_title),
        subtitle = stringResource(R.string.settings_working_hours_security_bypass_desc),
        checked = workingHours.securityAlertsBypassWorkingHours,
        enabled = enabled,
        onCheckedChange = { checked ->
            if (checked) haptics.toggleOn() else haptics.toggleOff()
            callbacks.onToggleSecurityAlertsBypassWorkingHours(checked)
        },
    )
}

@Composable
internal fun AlertReasonsDisclosureSection(
    alertReasons: Set<NotificationReason>,
    expanded: Boolean,
    enabled: Boolean,
    haptics: LitHubHaptics,
    onToggleExpanded: () -> Unit,
    onToggleReason: (NotificationReason, Boolean) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val totalReasonCount = WorkingHoursConfig.CONFIGURABLE_ALERT_REASONS.size
    val activeReasonCount = WorkingHoursConfig.CONFIGURABLE_ALERT_REASONS.count { it in alertReasons }

    Spacer(modifier = Modifier.height(16.dp))
    LitHubZenDisclosureRow(
        label = stringResource(R.string.settings_section_alert_reasons),
        subtitle =
            pluralStringResource(
                R.plurals.settings_alert_reasons_active_subtitle,
                activeReasonCount,
                activeReasonCount,
                totalReasonCount,
            ),
        expanded = expanded,
        onToggle = onToggleExpanded,
        pillContainer = true,
    )
    AnimatedVisibility(
        visible = expanded,
        enter = LitHubMotion.expandEnter(),
        exit = LitHubMotion.collapseExit(),
    ) {
        SettingsGroupCard {
            Text(
                text = stringResource(R.string.settings_alert_reasons_helper),
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            WorkingHoursConfig.CONFIGURABLE_ALERT_REASONS.forEach { reason ->
                val checked = reason in alertReasons
                SettingsToggleRow(
                    icon = if (checked) LitHubIcons.NotificationsNone else LitHubIcons.NotificationsOff,
                    title = stringResource(LitHubSyncWorker.reasonLabelRes(reason)),
                    subtitle = ALERT_REASON_DESCRIPTIONS[reason] ?: "Other GitHub notification events",
                    checked = checked,
                    enabled = enabled,
                    onCheckedChange = { isEnabled ->
                        if (isEnabled) haptics.toggleOn() else haptics.toggleOff()
                        onToggleReason(reason, isEnabled)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkingHoursTimePickerHost(
    editingTimeTarget: String,
    workingHours: WorkingHoursConfig,
    callbacks: SettingsCallbacks,
    onDismiss: () -> Unit,
) {
    val isStart = editingTimeTarget == "start"
    val initialMinute = if (isStart) workingHours.startMinuteOfDay else workingHours.endMinuteOfDay
    val clamped = initialMinute.coerceIn(0, WorkingHoursConfig.MAX_MINUTE_OF_DAY)
    val pickerState =
        rememberTimePickerState(
            initialHour = clamped / WorkingHoursConfig.MINUTES_PER_HOUR,
            initialMinute = clamped % WorkingHoursConfig.MINUTES_PER_HOUR,
            is24Hour = true,
        )
    val titleRes = if (isStart) R.string.settings_working_hours_pick_start else R.string.settings_working_hours_pick_end

    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
        },
        text = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = pickerState)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val minuteOfDay = pickerState.hour * WorkingHoursConfig.MINUTES_PER_HOUR + pickerState.minute
                    if (isStart) {
                        callbacks.onSelectWorkingHoursStartMinute(minuteOfDay)
                    } else {
                        callbacks.onSelectWorkingHoursEndMinute(minuteOfDay)
                    }
                    onDismiss()
                },
            ) { Text(text = stringResource(android.R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(android.R.string.cancel)) }
        },
    )
}

private fun dayOfWeekShortLabel(day: DayOfWeek): String =
    when (day) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
    }

private fun formatActiveDaysSummary(days: Set<DayOfWeek>): String =
    when {
        days == WorkingHoursConfig.DEFAULT_ACTIVE_DAYS -> "Mon–Fri"
        days.size == WorkingHoursConfig.ORDERED_DAYS.size -> "Every day"
        else -> WorkingHoursConfig.ORDERED_DAYS.filter { it in days }.joinToString(", ") { dayOfWeekShortLabel(it) }
    }

private val ALERT_REASON_DESCRIPTIONS: Map<NotificationReason, String> =
    mapOf(
        NotificationReason.REVIEW_REQUESTED to "Pull requests awaiting your review",
        NotificationReason.MENTION to "Direct @mentions in issues, PRs, or comments",
        NotificationReason.TEAM_MENTION to "Mentions of teams you belong to",
        NotificationReason.ASSIGN to "Issues or pull requests assigned to you",
        NotificationReason.APPROVAL_REQUESTED to "Deployment or workflow approval requests",
        NotificationReason.SECURITY_ALERT to "Dependabot and repository security advisories",
        NotificationReason.COMMENT to "New comments on threads you participate in",
        NotificationReason.AUTHOR to "Activity on issues or PRs you created",
        NotificationReason.CI_ACTIVITY to "Workflow and CI status updates",
        NotificationReason.STATE_CHANGE to "Opened, closed, or merged thread updates",
        NotificationReason.INVITATION to "Repository and organization invitations",
        NotificationReason.SUBSCRIBED to "Updates on watched repositories and threads",
        NotificationReason.MANUAL to "Threads you subscribed to manually",
        NotificationReason.OTHER to "Other GitHub notification events",
    )
