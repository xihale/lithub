package com.lithub.android.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.litHubMinTouchTarget
import com.lithub.android.core.designsystem.component.rememberLitHubUnsavedDraftGuard
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.UserProfileDetail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileSheet(
    initialDraft: EditProfileDraft,
    isSaving: Boolean,
    errorMessage: String?,
    onSave: (EditProfileDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(initialDraft.name) { mutableStateOf(initialDraft.name) }
    var bio by rememberSaveable(initialDraft.bio) { mutableStateOf(initialDraft.bio) }
    var company by rememberSaveable(initialDraft.company) { mutableStateOf(initialDraft.company) }
    var location by rememberSaveable(initialDraft.location) { mutableStateOf(initialDraft.location) }
    var website by rememberSaveable(initialDraft.blog) { mutableStateOf(initialDraft.blog) }
    var twitter by rememberSaveable(initialDraft.twitterUsername) { mutableStateOf(initialDraft.twitterUsername) }

    val draft = EditProfileDraft(name, bio, company, location, website, twitter)
    val hasUnsavedChanges = draft != initialDraft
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
    val bioLength = bio.trim().length
    val isBioOverLimit = bioLength > UserProfileDetail.MAX_BIO_LENGTH

    LitHubModalBottomSheet(
        onDismissRequest = guard::requestExit,
        sheetState = sheetState,
        dismissEnabled = !isSaving,
        shouldInterceptDismiss = { hasUnsavedChanges || isSaving },
        contentWindowInsets = { WindowInsets.navigationBars.union(WindowInsets.ime) },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ProfileSheetHeader(
                title = stringResource(R.string.profile_edit_title),
                isSaving = isSaving,
                saveEnabled = !isBioOverLimit,
                onSaveClick = { onSave(draft) },
            )
            LitHubHairlineDivider()
            EditProfileFormContent(
                draft = draft,
                bioLength = bioLength,
                isBioOverLimit = isBioOverLimit,
                isSaving = isSaving,
                errorMessage = errorMessage,
                onNameChange = { name = it },
                onBioChange = { bio = it },
                onCompanyChange = { company = it },
                onLocationChange = { location = it },
                onWebsiteChange = { website = it },
                onTwitterChange = { twitter = it },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberGuardedProfileSheetState(
    hasUnsavedChanges: Boolean,
    isSaving: Boolean,
    onInterceptDismiss: () -> Unit,
) = run {
    val latestHasUnsavedChanges by rememberUpdatedState(hasUnsavedChanges)
    val latestIsSaving by rememberUpdatedState(isSaving)
    val latestOnInterceptDismiss by rememberUpdatedState(onInterceptDismiss)
    rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { targetValue ->
            if (targetValue == SheetValue.Hidden && (latestIsSaving || latestHasUnsavedChanges)) {
                if (!latestIsSaving) {
                    latestOnInterceptDismiss()
                }
                false
            } else {
                true
            }
        },
    )
}

@Composable
internal fun ProfileSheetHeader(
    title: String,
    isSaving: Boolean,
    saveEnabled: Boolean,
    onSaveClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(
            onClick = onSaveClick,
            enabled = !isSaving && saveEnabled,
            modifier = Modifier.litHubMinTouchTarget(),
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = stringResource(R.string.profile_action_save),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun EditProfileFormContent(
    draft: EditProfileDraft,
    bioLength: Int,
    isBioOverLimit: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    onNameChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onCompanyChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onWebsiteChange: (String) -> Unit,
    onTwitterChange: (String) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!errorMessage.isNullOrBlank()) {
            ProfileSheetErrorBanner(message = errorMessage)
        }
        ProfileSingleLineField(
            label = stringResource(R.string.profile_field_name),
            value = draft.name,
            onValueChange = onNameChange,
            enabled = !isSaving,
        )
        EditProfileBioField(
            bio = draft.bio,
            bioLength = bioLength,
            isBioOverLimit = isBioOverLimit,
            enabled = !isSaving,
            onBioChange = onBioChange,
        )
        ProfileSingleLineField(
            label = stringResource(R.string.profile_field_company),
            value = draft.company,
            onValueChange = onCompanyChange,
            enabled = !isSaving,
        )
        ProfileSingleLineField(
            label = stringResource(R.string.profile_field_location),
            value = draft.location,
            onValueChange = onLocationChange,
            enabled = !isSaving,
        )
        ProfileSingleLineField(
            label = stringResource(R.string.profile_field_website),
            value = draft.blog,
            onValueChange = onWebsiteChange,
            enabled = !isSaving,
            keyboardType = KeyboardType.Uri,
        )
        ProfileSingleLineField(
            label = stringResource(R.string.profile_field_twitter),
            value = draft.twitterUsername,
            onValueChange = onTwitterChange,
            enabled = !isSaving,
            imeAction = ImeAction.Done,
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ProfileSingleLineField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
) {
    ProfileLabeledField(label = label) {
        LitHubOutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            shape = LitHubControlShape,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = keyboardType,
                    imeAction = imeAction,
                ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun EditProfileBioField(
    bio: String,
    bioLength: Int,
    isBioOverLimit: Boolean,
    enabled: Boolean,
    onBioChange: (String) -> Unit,
) {
    ProfileLabeledField(label = stringResource(R.string.profile_field_bio)) {
        LitHubOutlinedTextField(
            value = bio,
            onValueChange = onBioChange,
            enabled = enabled,
            minLines = 2,
            maxLines = 4,
            isError = isBioOverLimit,
            shape = LitHubControlShape,
            placeholder = {
                Text(text = stringResource(R.string.profile_field_bio_placeholder))
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isBioOverLimit) {
                Text(
                    text =
                        stringResource(
                            R.string.profile_field_bio_too_long,
                            UserProfileDetail.MAX_BIO_LENGTH,
                        ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                Spacer(modifier = Modifier.size(1.dp))
            }
            Text(
                text =
                    stringResource(
                        R.string.profile_field_bio_counter,
                        bioLength,
                        UserProfileDetail.MAX_BIO_LENGTH,
                    ),
                style = MaterialTheme.typography.labelSmall,
                color =
                    if (isBioOverLimit) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        }
    }
}

@Composable
internal fun ProfileLabeledField(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

@Composable
internal fun ProfileSheetErrorBanner(message: String) {
    val extended = LitHubTheme.extendedColors
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(LitHubControlShape)
                .background(extended.coralContainer)
                .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = extended.coral,
        )
    }
}
