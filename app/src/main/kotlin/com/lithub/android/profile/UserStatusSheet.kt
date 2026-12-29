package com.lithub.android.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubSwitchRow
import com.lithub.android.core.designsystem.component.litHubMinTouchTarget
import com.lithub.android.core.designsystem.component.rememberLitHubUnsavedDraftGuard
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.UserStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

private val STATUS_EMOJI_PRESETS = listOf("💻", "🎯", "🌴", "🏠", "🤒", "📅", "🚀", "☕")
private const val STATUS_EXPIRE_THIRTY_MINUTES = 30L
private const val STATUS_EXPIRE_ONE_HOUR = 1L
private const val STATUS_EXPIRE_FOUR_HOURS = 4L
private const val END_OF_DAY_HOUR = 23
private const val END_OF_DAY_MINUTE = 59
private const val END_OF_DAY_SECOND = 59

internal enum class StatusExpirationPreset(
    @param:StringRes val labelResId: Int,
) {
    NEVER(R.string.profile_status_expire_never),
    THIRTY_MINUTES(R.string.profile_status_expire_30m),
    ONE_HOUR(R.string.profile_status_expire_1h),
    FOUR_HOURS(R.string.profile_status_expire_4h),
    TODAY(R.string.profile_status_expire_today),
    THIS_WEEK(R.string.profile_status_expire_week),
    ;

    fun computeExpiresAtIso(
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String? {
        val endOfDay = LocalTime.of(END_OF_DAY_HOUR, END_OF_DAY_MINUTE, END_OF_DAY_SECOND)
        return when (this) {
            NEVER -> null
            THIRTY_MINUTES -> now.plus(STATUS_EXPIRE_THIRTY_MINUTES, ChronoUnit.MINUTES).toString()
            ONE_HOUR -> now.plus(STATUS_EXPIRE_ONE_HOUR, ChronoUnit.HOURS).toString()
            FOUR_HOURS -> now.plus(STATUS_EXPIRE_FOUR_HOURS, ChronoUnit.HOURS).toString()
            TODAY ->
                ZonedDateTime
                    .ofInstant(now, zoneId)
                    .with(endOfDay)
                    .toInstant()
                    .toString()
            THIS_WEEK ->
                ZonedDateTime
                    .ofInstant(now, zoneId)
                    .with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                    .with(endOfDay)
                    .toInstant()
                    .toString()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserStatusSheet(
    currentStatus: UserStatus?,
    isSaving: Boolean,
    errorMessage: String?,
    onSave: (emoji: String?, message: String?, limitedAvailability: Boolean, expiresAt: String?) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val activeStatus = currentStatus?.takeUnless { it.isEmpty }
    var selectedEmoji by rememberSaveable(activeStatus?.emoji) { mutableStateOf(activeStatus?.emoji.orEmpty()) }
    var message by rememberSaveable(activeStatus?.message) { mutableStateOf(activeStatus?.message.orEmpty()) }
    var isBusy by rememberSaveable(activeStatus?.indicatesLimitedAvailability) {
        mutableStateOf(activeStatus?.indicatesLimitedAvailability ?: false)
    }
    var expirationPresetName by rememberSaveable { mutableStateOf(StatusExpirationPreset.NEVER.name) }
    val selectedExpiration =
        StatusExpirationPreset.entries.firstOrNull { it.name == expirationPresetName } ?: StatusExpirationPreset.NEVER
    val hasUnsavedChanges =
        hasUnsavedStatusChanges(
            activeStatus = activeStatus,
            selectedEmoji = selectedEmoji,
            message = message,
            isBusy = isBusy,
            selectedExpiration = selectedExpiration,
        )
    val guard =
        rememberLitHubUnsavedDraftGuard(
            hasUnsavedChanges = hasUnsavedChanges,
            isSubmitting = isSaving,
            onConfirmExit = onDismiss,
            interceptSystemBack = false,
        )
    val sheetState =
        rememberGuardedProfileSheetState(
            hasUnsavedChanges = hasUnsavedChanges,
            isSaving = isSaving,
            onInterceptDismiss = guard::requestExit,
        )
    val titleResId =
        if (activeStatus != null) R.string.profile_status_sheet_edit_title else R.string.profile_status_sheet_title

    LitHubModalBottomSheet(
        onDismissRequest = guard::requestExit,
        sheetState = sheetState,
        dismissEnabled = !isSaving,
        shouldInterceptDismiss = { hasUnsavedChanges || isSaving },
        contentWindowInsets = { WindowInsets.navigationBars.union(WindowInsets.ime) },
    ) {
        UserStatusSheetBody(
            title = stringResource(titleResId),
            selectedEmoji = selectedEmoji,
            message = message,
            isBusy = isBusy,
            selectedExpiration = selectedExpiration,
            hasActiveStatus = activeStatus != null,
            isSaving = isSaving,
            errorMessage = errorMessage,
            onSave = onSave,
            onEmojiToggle = { preset -> selectedEmoji = if (selectedEmoji == preset) "" else preset },
            onMessageChange = { message = it },
            onBusyChange = { isBusy = it },
            onExpirationSelect = { expirationPresetName = it.name },
            onClear = onClear,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun UserStatusSheetBody(
    title: String,
    selectedEmoji: String,
    message: String,
    isBusy: Boolean,
    selectedExpiration: StatusExpirationPreset,
    hasActiveStatus: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    onSave: (emoji: String?, message: String?, limitedAvailability: Boolean, expiresAt: String?) -> Unit,
    onEmojiToggle: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onBusyChange: (Boolean) -> Unit,
    onExpirationSelect: (StatusExpirationPreset) -> Unit,
    onClear: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        ProfileSheetHeader(
            title = title,
            isSaving = isSaving,
            saveEnabled = selectedEmoji.isNotBlank() || message.isNotBlank() || isBusy,
            onSaveClick = {
                onSave(
                    selectedEmoji.takeIf { it.isNotBlank() },
                    message.trim().takeIf { it.isNotBlank() },
                    isBusy,
                    selectedExpiration.computeExpiresAtIso(),
                )
            },
        )
        LitHubHairlineDivider()
        UserStatusSheetContent(
            selectedEmoji = selectedEmoji,
            message = message,
            isBusy = isBusy,
            selectedExpiration = selectedExpiration,
            hasActiveStatus = hasActiveStatus,
            isSaving = isSaving,
            errorMessage = errorMessage,
            onEmojiToggle = onEmojiToggle,
            onMessageChange = onMessageChange,
            onBusyChange = onBusyChange,
            onExpirationSelect = onExpirationSelect,
            onClear = onClear,
        )
    }
}

private fun hasUnsavedStatusChanges(
    activeStatus: UserStatus?,
    selectedEmoji: String,
    message: String,
    isBusy: Boolean,
    selectedExpiration: StatusExpirationPreset,
): Boolean =
    selectedEmoji != activeStatus?.emoji.orEmpty() ||
        message != activeStatus?.message.orEmpty() ||
        isBusy != (activeStatus?.indicatesLimitedAvailability ?: false) ||
        selectedExpiration != StatusExpirationPreset.NEVER

@Suppress("LongParameterList")
@Composable
private fun UserStatusSheetContent(
    selectedEmoji: String,
    message: String,
    isBusy: Boolean,
    selectedExpiration: StatusExpirationPreset,
    hasActiveStatus: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    onEmojiToggle: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onBusyChange: (Boolean) -> Unit,
    onExpirationSelect: (StatusExpirationPreset) -> Unit,
    onClear: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!errorMessage.isNullOrBlank()) {
            ProfileSheetErrorBanner(message = errorMessage)
        }
        UserStatusEmojiPicker(selectedEmoji = selectedEmoji, enabled = !isSaving, onEmojiToggle = onEmojiToggle)
        ProfileLabeledField(label = stringResource(R.string.profile_status_message_label)) {
            LitHubOutlinedTextField(
                value = message,
                onValueChange = onMessageChange,
                enabled = !isSaving,
                singleLine = true,
                shape = LitHubControlShape,
                placeholder = { Text(text = stringResource(R.string.profile_status_message_placeholder)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        LitHubSwitchRow(
            title = stringResource(R.string.profile_status_busy_title),
            subtitle = stringResource(R.string.profile_status_busy_subtitle),
            checked = isBusy,
            onCheckedChange = onBusyChange,
            enabled = !isSaving,
        )
        UserStatusExpirationPicker(
            selectedExpiration = selectedExpiration,
            enabled = !isSaving,
            onExpirationSelect = onExpirationSelect,
        )
        if (hasActiveStatus) {
            OutlinedButton(
                onClick = onClear,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().litHubMinTouchTarget(),
            ) {
                Text(
                    text = stringResource(R.string.profile_status_action_clear),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun UserStatusEmojiPicker(
    selectedEmoji: String,
    enabled: Boolean,
    onEmojiToggle: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    ProfileLabeledField(label = stringResource(R.string.profile_status_emoji_label)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            STATUS_EMOJI_PRESETS.forEach { preset ->
                val isSelected = selectedEmoji == preset
                Box(
                    modifier =
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    extended.surfaceInset
                                },
                            ).selectable(
                                selected = isSelected,
                                enabled = enabled,
                                role = Role.RadioButton,
                            ) {
                                onEmojiToggle(preset)
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = preset,
                        fontSize = 20.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun UserStatusExpirationPicker(
    selectedExpiration: StatusExpirationPreset,
    enabled: Boolean,
    onExpirationSelect: (StatusExpirationPreset) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    ProfileLabeledField(label = stringResource(R.string.profile_status_clear_after_label)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusExpirationPreset.entries.forEach { preset ->
                val isSelected = selectedExpiration == preset
                Box(
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .litHubMinTouchTarget()
                            .selectable(
                                selected = isSelected,
                                enabled = enabled,
                                role = Role.RadioButton,
                            ) {
                                onExpirationSelect(preset)
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = CircleShape,
                        color =
                            if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        border =
                            BorderStroke(
                                1.dp,
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    extended.cardBorder
                                },
                            ),
                    ) {
                        Text(
                            text = stringResource(preset.labelResId),
                            style = MaterialTheme.typography.labelMedium,
                            color =
                                if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
