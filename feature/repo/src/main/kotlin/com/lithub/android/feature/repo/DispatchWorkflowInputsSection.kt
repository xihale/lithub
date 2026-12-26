package com.lithub.android.feature.repo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.WorkflowDispatchInput
import com.lithub.android.core.model.WorkflowDispatchInputError
import com.lithub.android.core.model.WorkflowDispatchInputType

@Composable
internal fun DispatchWorkflowInputsSection(
    inputsState: DispatchWorkflowInputsState,
    values: Map<String, String>,
    validationErrors: Map<String, WorkflowDispatchInputError>,
    enabled: Boolean,
    onValueChange: (key: String, value: String) -> Unit,
    onRetry: () -> Unit,
    onViewWorkflowYaml: () -> Unit,
) {
    when {
        inputsState.isLoading ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(R.string.repo_dispatch_inputs_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        inputsState.loadError != null ->
            DispatchInputsNoticeCard(
                message = stringResource(R.string.repo_dispatch_inputs_load_failed),
                showRetry = true,
                showViewYaml = inputsState.workflowPath.isNotBlank(),
                enabled = enabled,
                onRetry = onRetry,
                onViewWorkflowYaml = onViewWorkflowYaml,
            )
        inputsState.parseError != null ->
            DispatchInputsNoticeCard(
                message = stringResource(R.string.repo_dispatch_inputs_parse_failed, inputsState.parseError),
                showRetry = true,
                showViewYaml = inputsState.workflowPath.isNotBlank(),
                enabled = enabled,
                onRetry = onRetry,
                onViewWorkflowYaml = onViewWorkflowYaml,
            )
        !inputsState.hasWorkflowDispatchTrigger ->
            DispatchInputsNoticeCard(
                message = stringResource(R.string.repo_dispatch_inputs_no_trigger),
                showRetry = false,
                showViewYaml = inputsState.workflowPath.isNotBlank(),
                enabled = enabled,
                onRetry = onRetry,
                onViewWorkflowYaml = onViewWorkflowYaml,
            )
        inputsState.inputs.isNotEmpty() ->
            DispatchInputsFormList(
                inputsState = inputsState,
                values = values,
                validationErrors = validationErrors,
                enabled = enabled,
                onValueChange = onValueChange,
            )
    }
}

@Composable
private fun DispatchInputsNoticeCard(
    message: String,
    showRetry: Boolean,
    showViewYaml: Boolean,
    enabled: Boolean,
    onRetry: () -> Unit,
    onViewWorkflowYaml: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(LitHubControlShape)
                .background(extended.surfaceInset)
                .border(width = 1.dp, color = extended.cardBorder, shape = LitHubControlShape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (showRetry || showViewYaml) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showViewYaml) {
                    TextButton(onClick = onViewWorkflowYaml, enabled = enabled) {
                        Text(text = stringResource(R.string.repo_dispatch_view_yaml))
                    }
                }
                if (showRetry) {
                    TextButton(onClick = onRetry, enabled = enabled) {
                        Text(text = stringResource(R.string.repo_action_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun DispatchInputsFormList(
    inputsState: DispatchWorkflowInputsState,
    values: Map<String, String>,
    validationErrors: Map<String, WorkflowDispatchInputError>,
    enabled: Boolean,
    onValueChange: (key: String, value: String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.repo_dispatch_inputs_section_title),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (inputsState.truncatedCount > 0) {
            Text(
                text =
                    pluralStringResource(
                        id = R.plurals.repo_dispatch_inputs_truncated_notice,
                        count = inputsState.truncatedCount,
                        inputsState.truncatedCount,
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        inputsState.inputs.forEach { input ->
            val currentValue = values[input.key].orEmpty()
            val error = validationErrors[input.key]
            DispatchWorkflowInputControl(
                input = input,
                value = currentValue,
                error = error,
                environments = inputsState.environments,
                isLoadingEnvironments = inputsState.isLoadingEnvironments,
                enabled = enabled,
                onValueChange = { updated -> onValueChange(input.key, updated) },
            )
        }
    }
}

@Composable
private fun DispatchWorkflowInputControl(
    input: WorkflowDispatchInput,
    value: String,
    error: WorkflowDispatchInputError?,
    environments: List<String>,
    isLoadingEnvironments: Boolean,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
) {
    when (input.type) {
        WorkflowDispatchInputType.BOOLEAN ->
            DispatchBooleanInputField(
                input = input,
                checked = value.equals("true", ignoreCase = true),
                enabled = enabled,
                onCheckedChange = { checked -> onValueChange(if (checked) "true" else "false") },
            )
        WorkflowDispatchInputType.CHOICE ->
            DispatchDropdownOrTextInputField(
                input = input,
                value = value,
                options = input.options,
                dropdownPlaceholder = stringResource(R.string.repo_dispatch_input_select_option),
                textPlaceholder = "",
                isLoading = false,
                error = error,
                enabled = enabled,
                onValueChange = onValueChange,
            )
        WorkflowDispatchInputType.ENVIRONMENT ->
            DispatchDropdownOrTextInputField(
                input = input,
                value = value,
                options = environments,
                dropdownPlaceholder = stringResource(R.string.repo_dispatch_input_select_environment),
                textPlaceholder = stringResource(R.string.repo_dispatch_input_environment_placeholder),
                isLoading = isLoadingEnvironments,
                error = error,
                enabled = enabled,
                onValueChange = onValueChange,
            )
        WorkflowDispatchInputType.NUMBER ->
            DispatchTextInputField(
                input = input,
                value = value,
                placeholder = stringResource(R.string.repo_dispatch_input_number_placeholder),
                keyboardType = KeyboardType.Decimal,
                error = error,
                enabled = enabled,
                onValueChange = onValueChange,
            )
        WorkflowDispatchInputType.STRING ->
            DispatchTextInputField(
                input = input,
                value = value,
                placeholder = "",
                keyboardType = KeyboardType.Text,
                error = error,
                enabled = enabled,
                onValueChange = onValueChange,
            )
    }
}

@Composable
private fun DispatchDropdownOrTextInputField(
    input: WorkflowDispatchInput,
    value: String,
    options: List<String>,
    dropdownPlaceholder: String,
    textPlaceholder: String,
    isLoading: Boolean,
    error: WorkflowDispatchInputError?,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
) {
    if (options.isNotEmpty()) {
        DispatchDropdownInputField(
            input = input,
            selectedValue = value,
            options = options,
            placeholder = dropdownPlaceholder,
            isLoading = isLoading,
            error = error,
            enabled = enabled,
            onSelect = onValueChange,
        )
    } else {
        DispatchTextInputField(
            input = input,
            value = value,
            placeholder = textPlaceholder,
            keyboardType = KeyboardType.Text,
            error = error,
            enabled = enabled,
            onValueChange = onValueChange,
        )
    }
}

@Composable
private fun DispatchBooleanInputField(
    input: WorkflowDispatchInput,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(LitHubControlShape)
                .border(width = 1.dp, color = extended.cardBorder, shape = LitHubControlShape)
                .clickable(enabled = enabled) { onCheckedChange(!checked) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = if (input.required) "${input.key} *" else input.key,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (input.description.isNotBlank()) {
                Text(
                    text = input.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun DispatchTextInputField(
    input: WorkflowDispatchInput,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    error: WorkflowDispatchInputError?,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isError = error != null
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DispatchInputLabelHeader(input = input, isError = isError)
        LitHubOutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder.takeIf { it.isNotBlank() }?.let { text -> { Text(text) } },
            singleLine = true,
            isError = isError,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
            val errorRes =
                if (error == WorkflowDispatchInputError.REQUIRED) {
                    R.string.repo_dispatch_input_required_error
                } else {
                    R.string.repo_dispatch_input_number_error
                }
            Text(
                text = stringResource(errorRes),
                style = MaterialTheme.typography.bodySmall,
                color = extended.coral,
            )
        }
    }
}

@Composable
private fun DispatchDropdownInputField(
    input: WorkflowDispatchInput,
    selectedValue: String,
    options: List<String>,
    placeholder: String,
    isLoading: Boolean,
    error: WorkflowDispatchInputError?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isError = error != null
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DispatchInputLabelHeader(input = input, isError = isError)
        Box(modifier = Modifier.fillMaxWidth()) {
            DispatchDropdownTriggerRow(
                selectedValue = selectedValue,
                placeholder = placeholder,
                isLoading = isLoading,
                isError = isError,
                enabled = enabled && options.isNotEmpty(),
                onClick = { expanded = true },
            )
            LitHubDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                if (!input.required) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.repo_dispatch_input_clear_selection)) },
                        onClick = {
                            expanded = false
                            onSelect("")
                        },
                    )
                }
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                fontWeight = if (option == selectedValue) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        },
                    )
                }
            }
        }
        if (error != null) {
            val errorRes =
                if (error == WorkflowDispatchInputError.REQUIRED) {
                    R.string.repo_dispatch_input_required_error
                } else {
                    R.string.repo_dispatch_input_number_error
                }
            Text(
                text = stringResource(errorRes),
                style = MaterialTheme.typography.bodySmall,
                color = extended.coral,
            )
        }
    }
}

@Composable
private fun DispatchDropdownTriggerRow(
    selectedValue: String,
    placeholder: String,
    isLoading: Boolean,
    isError: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(LitHubControlShape)
                .background(extended.codeWell, LitHubControlShape)
                .border(
                    width = 1.dp,
                    color = if (isError) extended.coral else extended.cardBorder,
                    shape = LitHubControlShape,
                ).clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = selectedValue.ifBlank { placeholder },
            style = MaterialTheme.typography.bodyMedium,
            color = if (selectedValue.isBlank()) extended.textTertiary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp)
        } else {
            Icon(
                imageVector = LitHubIcons.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DispatchInputLabelHeader(
    input: WorkflowDispatchInput,
    isError: Boolean,
) {
    val extended = LitHubTheme.extendedColors
    Text(
        text = if (input.required) "${input.key} *" else input.key,
        style = MaterialTheme.typography.titleSmall,
        color = if (isError) extended.coral else MaterialTheme.colorScheme.onSurface,
    )
    if (input.description.isNotBlank()) {
        Text(
            text = input.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
