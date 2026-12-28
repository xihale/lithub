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
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun RepoCodeEditSheet(
    baseBranch: String,
    state: FileEditSheetState,
    draftFlows: FileEditDraftFlows,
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

    val hasUnsavedChanges by draftFlows.hasUnsavedChanges.collectAsStateWithLifecycle()
    val titleText =
        stringResource(
            when (state.mode) {
                FileEditMode.CREATE -> R.string.repo_code_edit_new_file
                FileEditMode.EDIT -> R.string.repo_code_edit_edit_file
                FileEditMode.DELETE -> R.string.repo_code_edit_delete_file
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
            FileEditFormBody(
                baseBranch = baseBranch,
                state = state,
                draftFlows = draftFlows,
                onPathChange = onPathChange,
                onContentChange = onContentChange,
                onCommitMessageChange = onCommitMessageChange,
                onCommitTargetChange = onCommitTargetChange,
                onNewBranchNameChange = onNewBranchNameChange,
                onPrTitleChange = onPrTitleChange,
                onPrBodyChange = onPrBodyChange,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            FileEditBottomActionBar(
                state = state,
                onSubmit = onSubmit,
                onDismiss = onDismiss,
            )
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
private fun FileEditFormBody(
    baseBranch: String,
    state: FileEditSheetState,
    draftFlows: FileEditDraftFlows,
    onPathChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onCommitMessageChange: (String) -> Unit,
    onCommitTargetChange: (FileCommitTarget) -> Unit,
    onNewBranchNameChange: (String) -> Unit,
    onPrTitleChange: (String) -> Unit,
    onPrBodyChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDelete = state.mode == FileEditMode.DELETE
    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FileEditPathField(
            isCreate = state.mode == FileEditMode.CREATE,
            isDelete = isDelete,
            isSubmitting = state.isSubmitting,
            pathFlow = draftFlows.path,
            onPathChange = onPathChange,
        )
        if (isDelete) {
            Text(
                text = stringResource(R.string.repo_code_edit_delete_warning, baseBranch),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FileEditContentField(state.isSubmitting, draftFlows.content, onContentChange)
        }
        FileEditCommitMessageField(
            mode = state.mode,
            isSubmitting = state.isSubmitting,
            pathFlow = draftFlows.path,
            commitMessageFlow = draftFlows.commitMessage,
            onCommitMessageChange = onCommitMessageChange,
        )
        FileEditCommitTargetSection(baseBranch, state.commitTarget, state.isSubmitting, onCommitTargetChange)
        if (state.commitTarget == FileCommitTarget.NEW_BRANCH_PR) {
            FileEditNewBranchNameField(state.isSubmitting, draftFlows.newBranchName, onNewBranchNameChange)
            FileEditPrTitleField(state.isSubmitting, draftFlows.prTitle, onPrTitleChange)
            FileEditPrBodyField(state.isSubmitting, draftFlows.prBody, onPrBodyChange)
        }
        state.errorMessage?.let { error ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(LitHubControlShape)
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = error.asString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun FileEditCommitTargetSection(
    baseBranch: String,
    commitTarget: FileCommitTarget,
    isSubmitting: Boolean,
    onCommitTargetChange: (FileCommitTarget) -> Unit,
) {
    val haptics = rememberLitHubHaptics()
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
                selected = commitTarget == FileCommitTarget.DIRECT,
                onClick = {
                    haptics.segmentTick()
                    onCommitTargetChange(FileCommitTarget.DIRECT)
                },
                enabled = !isSubmitting,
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
                selected = commitTarget == FileCommitTarget.NEW_BRANCH_PR,
                onClick = {
                    haptics.segmentTick()
                    onCommitTargetChange(FileCommitTarget.NEW_BRANCH_PR)
                },
                enabled = !isSubmitting,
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
}

@Composable
private fun FileEditBottomActionBar(
    state: FileEditSheetState,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val colors = MaterialTheme.colorScheme
    val haptics = rememberLitHubHaptics()
    val isDelete = state.mode == FileEditMode.DELETE
    val isPr = state.commitTarget == FileCommitTarget.NEW_BRANCH_PR
    val submitLabel =
        stringResource(
            when {
                isPr && isDelete -> R.string.repo_code_edit_delete_and_open_pr
                isPr -> R.string.repo_code_edit_commit_and_open_pr
                isDelete -> R.string.repo_code_edit_delete_file
                state.mode == FileEditMode.CREATE -> R.string.repo_code_edit_create_and_commit
                else -> R.string.repo_code_edit_commit_changes
            },
        )
    val submitColors =
        if (isDelete) {
            ButtonDefaults.buttonColors(containerColor = extended.coral, contentColor = colors.onError)
        } else {
            ButtonDefaults.buttonColors()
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
        ) { Text(stringResource(R.string.repo_action_cancel)) }
        Button(
            onClick = {
                haptics.confirm()
                onSubmit()
            },
            enabled = !state.isSubmitting,
            shape = LitHubControlShape,
            colors = submitColors,
            modifier = Modifier.weight(1.4f),
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(Modifier.size(16.dp), color = colors.onPrimary, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(text = submitLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FileEditPathField(
    isCreate: Boolean,
    isDelete: Boolean,
    isSubmitting: Boolean,
    pathFlow: StateFlow<String>,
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
            textStyle = LitHubTheme.codeTextStyle,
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
private fun FileEditContentField(
    isSubmitting: Boolean,
    contentFlow: StateFlow<String>,
    onContentChange: (String) -> Unit,
) {
    val content by contentFlow.collectAsStateWithLifecycle()
    LitHubOutlinedTextField(
        value = content,
        onValueChange = onContentChange,
        enabled = !isSubmitting,
        label = { Text(stringResource(R.string.repo_code_edit_file_content_label)) },
        placeholder = { Text(stringResource(R.string.repo_code_edit_file_content_placeholder)) },
        textStyle = LitHubTheme.codeTextStyle,
        minLines = 8,
        maxLines = 18,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp),
    )
}

@Composable
private fun FileEditCommitMessageField(
    mode: FileEditMode,
    isSubmitting: Boolean,
    pathFlow: StateFlow<String>,
    commitMessageFlow: StateFlow<String>,
    onCommitMessageChange: (String) -> Unit,
) {
    val commitMessage by commitMessageFlow.collectAsStateWithLifecycle()
    val placeholderText =
        when (mode) {
            FileEditMode.CREATE -> stringResource(R.string.repo_code_edit_commit_placeholder_create)
            FileEditMode.EDIT -> {
                val path by pathFlow.collectAsStateWithLifecycle()
                stringResource(
                    R.string.repo_code_edit_commit_placeholder_update,
                    path.substringAfterLast('/'),
                )
            }
            FileEditMode.DELETE -> {
                val path by pathFlow.collectAsStateWithLifecycle()
                stringResource(
                    R.string.repo_code_edit_commit_placeholder_delete,
                    path.substringAfterLast('/'),
                )
            }
        }
    LitHubOutlinedTextField(
        value = commitMessage,
        onValueChange = onCommitMessageChange,
        enabled = !isSubmitting,
        singleLine = true,
        label = { Text(stringResource(R.string.repo_code_edit_commit_message_label)) },
        placeholder = { Text(placeholderText) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun FileEditNewBranchNameField(
    isSubmitting: Boolean,
    newBranchNameFlow: StateFlow<String>,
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
private fun FileEditPrTitleField(
    isSubmitting: Boolean,
    prTitleFlow: StateFlow<String>,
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
private fun FileEditPrBodyField(
    isSubmitting: Boolean,
    prBodyFlow: StateFlow<String>,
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
