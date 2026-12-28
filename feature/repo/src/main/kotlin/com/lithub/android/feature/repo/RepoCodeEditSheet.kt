package com.lithub.android.feature.repo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubComposerScaffold
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubUnsavedChangesDialog
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun RepoCodeEditSheet(
    baseBranch: String,
    state: FileEditSheetState,
    pathFlow: StateFlow<String>,
    contentFlow: StateFlow<String>,
    commitMessageFlow: StateFlow<String>,
    newBranchNameFlow: StateFlow<String>,
    prTitleFlow: StateFlow<String>,
    prBodyFlow: StateFlow<String>,
    hasUnsavedChangesFlow: StateFlow<Boolean>,
    onPathChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onCommitMessageChange: (String) -> Unit,
    onCommitTargetChange: (FileCommitTarget) -> Unit,
    onNewBranchNameChange: (String) -> Unit,
    onPrTitleChange: (String) -> Unit,
    onPrBodyChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    onKeepEditing: () -> Unit,
    onConfirmDiscard: () -> Unit,
) {
    if (!state.isOpen) return

    val hasUnsavedChanges by hasUnsavedChangesFlow.collectAsStateWithLifecycle()
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()
    val isDelete = state.mode == FileEditMode.DELETE
    val isCreate = state.mode == FileEditMode.CREATE
    val titleText =
        stringResource(
            when (state.mode) {
                FileEditMode.CREATE -> R.string.repo_code_edit_new_file
                FileEditMode.EDIT -> R.string.repo_code_edit_edit_file
                FileEditMode.DELETE -> R.string.repo_code_edit_delete_file
            },
        )
    val submitLabel =
        stringResource(
            when {
                state.commitTarget == FileCommitTarget.NEW_BRANCH_PR && isDelete ->
                    R.string.repo_code_edit_delete_and_open_pr
                state.commitTarget == FileCommitTarget.NEW_BRANCH_PR -> R.string.repo_code_edit_commit_and_open_pr
                isDelete -> R.string.repo_code_edit_delete_file
                isCreate -> R.string.repo_code_edit_create_and_commit
                else -> R.string.repo_code_edit_commit_changes
            },
        )

    LitHubComposerScaffold(
        title = titleText,
        subtitle = stringResource(R.string.repo_code_edit_base_branch, baseBranch),
        hasUnsavedChanges = hasUnsavedChanges,
        isSubmitting = state.isSubmitting,
        onDismiss = onConfirmDiscard,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Path input (editable for CREATE, read-only badge for EDIT/DELETE)
                EditPathSection(
                    pathFlow = pathFlow,
                    isCreate = isCreate,
                    isDelete = isDelete,
                    isSubmitting = state.isSubmitting,
                    onPathChange = onPathChange,
                )

                // Monospaced text editor (CREATE & EDIT) or Delete confirmation note
                if (isDelete) {
                    Text(
                        text = stringResource(R.string.repo_code_edit_delete_warning, baseBranch),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    EditContentField(
                        contentFlow = contentFlow,
                        isSubmitting = state.isSubmitting,
                        onContentChange = onContentChange,
                    )
                }

                // Commit message
                EditCommitMessageField(
                    commitMessageFlow = commitMessageFlow,
                    pathFlow = pathFlow,
                    mode = state.mode,
                    isSubmitting = state.isSubmitting,
                    onCommitMessageChange = onCommitMessageChange,
                )

                // Target branch selector: direct commit vs new branch & PR
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.repo_code_edit_commit_target),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LitHubFilterChip(
                            selected = state.commitTarget == FileCommitTarget.DIRECT,
                            onClick = {
                                haptics.segmentTick()
                                onCommitTargetChange(FileCommitTarget.DIRECT)
                            },
                            enabled = !state.isSubmitting,
                            label = {
                                Text(
                                    text = stringResource(R.string.repo_code_edit_direct_target, baseBranch),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = LitHubIcons.Commit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                        LitHubFilterChip(
                            selected = state.commitTarget == FileCommitTarget.NEW_BRANCH_PR,
                            onClick = {
                                haptics.segmentTick()
                                onCommitTargetChange(FileCommitTarget.NEW_BRANCH_PR)
                            },
                            enabled = !state.isSubmitting,
                            label = { Text(stringResource(R.string.repo_code_edit_new_branch_pr), maxLines = 1) },
                            leadingIcon = {
                                Icon(
                                    imageVector = LitHubIcons.GitPullRequest,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                }

                if (state.commitTarget == FileCommitTarget.NEW_BRANCH_PR) {
                    EditNewBranchNameField(
                        newBranchNameFlow = newBranchNameFlow,
                        isSubmitting = state.isSubmitting,
                        onNewBranchNameChange = onNewBranchNameChange,
                    )
                    EditPrTitleField(
                        prTitleFlow = prTitleFlow,
                        isSubmitting = state.isSubmitting,
                        onPrTitleChange = onPrTitleChange,
                    )
                    EditPrBodyField(
                        prBodyFlow = prBodyFlow,
                        isSubmitting = state.isSubmitting,
                        onPrBodyChange = onPrBodyChange,
                    )
                }

                if (state.errorMessage != null) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(LitHubControlShape)
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = state.errorMessage.asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(extended.cardSurface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !state.isSubmitting,
                    shape = LitHubControlShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.repo_action_cancel))
                }
                Button(
                    onClick = {
                        haptics.confirm()
                        onSubmit()
                    },
                    enabled = !state.isSubmitting,
                    shape = LitHubControlShape,
                    colors =
                        if (isDelete) {
                            ButtonDefaults.buttonColors(
                                containerColor = extended.coral,
                                contentColor = MaterialTheme.colorScheme.onError,
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                    modifier = Modifier.weight(1.4f),
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(text = submitLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    if (state.showDiscardDialog) {
        LitHubUnsavedChangesDialog(
            onKeepEditing = onKeepEditing,
            onDiscard = onConfirmDiscard,
        )
    }
}

@Composable
private fun EditPathSection(
    pathFlow: StateFlow<String>,
    isCreate: Boolean,
    isDelete: Boolean,
    isSubmitting: Boolean,
    onPathChange: (String) -> Unit,
) {
    val path by pathFlow.collectAsStateWithLifecycle()
    val extended = LitHubTheme.extendedColors
    if (isCreate) {
        LitHubOutlinedTextField(
            value = path,
            onValueChange = onPathChange,
            enabled = !isSubmitting,
            singleLine = true,
            label = { Text(stringResource(R.string.repo_code_edit_file_path_label)) },
            placeholder = { Text(stringResource(R.string.repo_code_edit_file_path_placeholder)) },
            textStyle = LitHubCodeTextStyle,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(LitHubCodeShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isDelete) LitHubIcons.DeleteOutline else LitHubIcons.Description,
                contentDescription = null,
                tint = if (isDelete) extended.coral else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = path,
                style = LitHubMonoMetaTextStyle,
                color = if (isDelete) extended.coral else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun EditContentField(
    contentFlow: StateFlow<String>,
    isSubmitting: Boolean,
    onContentChange: (String) -> Unit,
) {
    val content by contentFlow.collectAsStateWithLifecycle()
    LitHubOutlinedTextField(
        value = content,
        onValueChange = onContentChange,
        enabled = !isSubmitting,
        label = { Text(stringResource(R.string.repo_code_edit_file_content_label)) },
        placeholder = { Text(stringResource(R.string.repo_code_edit_file_content_placeholder)) },
        textStyle = LitHubCodeTextStyle,
        minLines = 8,
        maxLines = 18,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp),
    )
}

@Composable
private fun EditCommitMessageField(
    commitMessageFlow: StateFlow<String>,
    pathFlow: StateFlow<String>,
    mode: FileEditMode,
    isSubmitting: Boolean,
    onCommitMessageChange: (String) -> Unit,
) {
    val commitMessage by commitMessageFlow.collectAsStateWithLifecycle()
    LitHubOutlinedTextField(
        value = commitMessage,
        onValueChange = onCommitMessageChange,
        enabled = !isSubmitting,
        singleLine = true,
        label = { Text(stringResource(R.string.repo_code_edit_commit_message_label)) },
        placeholder = {
            when (mode) {
                FileEditMode.CREATE ->
                    Text(stringResource(R.string.repo_code_edit_commit_placeholder_create))
                FileEditMode.EDIT -> {
                    val path by pathFlow.collectAsStateWithLifecycle()
                    Text(
                        stringResource(
                            R.string.repo_code_edit_commit_placeholder_update,
                            path.substringAfterLast('/'),
                        ),
                    )
                }
                FileEditMode.DELETE -> {
                    val path by pathFlow.collectAsStateWithLifecycle()
                    Text(
                        stringResource(
                            R.string.repo_code_edit_commit_placeholder_delete,
                            path.substringAfterLast('/'),
                        ),
                    )
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun EditNewBranchNameField(
    newBranchNameFlow: StateFlow<String>,
    isSubmitting: Boolean,
    onNewBranchNameChange: (String) -> Unit,
) {
    val newBranchName by newBranchNameFlow.collectAsStateWithLifecycle()
    LitHubOutlinedTextField(
        value = newBranchName,
        onValueChange = onNewBranchNameChange,
        enabled = !isSubmitting,
        singleLine = true,
        label = { Text(stringResource(R.string.repo_code_edit_new_branch_name_label)) },
        placeholder = { Text(stringResource(R.string.repo_code_edit_new_branch_name_placeholder)) },
        textStyle = LitHubMonoMetaTextStyle,
        leadingIcon = {
            Icon(
                imageVector = LitHubIcons.AccountTree,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun EditPrTitleField(
    prTitleFlow: StateFlow<String>,
    isSubmitting: Boolean,
    onPrTitleChange: (String) -> Unit,
) {
    val prTitle by prTitleFlow.collectAsStateWithLifecycle()
    LitHubOutlinedTextField(
        value = prTitle,
        onValueChange = onPrTitleChange,
        enabled = !isSubmitting,
        singleLine = true,
        label = { Text(stringResource(R.string.repo_code_edit_pr_title_label)) },
        placeholder = { Text(stringResource(R.string.repo_code_edit_pr_title_placeholder)) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun EditPrBodyField(
    prBodyFlow: StateFlow<String>,
    isSubmitting: Boolean,
    onPrBodyChange: (String) -> Unit,
) {
    val prBody by prBodyFlow.collectAsStateWithLifecycle()
    LitHubOutlinedTextField(
        value = prBody,
        onValueChange = onPrBodyChange,
        enabled = !isSubmitting,
        minLines = 2,
        maxLines = 4,
        label = { Text(stringResource(R.string.repo_code_edit_pr_description_label)) },
        modifier = Modifier.fillMaxWidth(),
    )
}
