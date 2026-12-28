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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubFullScreenSheetScaffold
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

@Composable
internal fun RepoCodeEditSheet(
    baseBranch: String,
    state: FileEditSheetState,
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

    LitHubFullScreenSheetScaffold(
        title = titleText,
        subtitle = stringResource(R.string.repo_code_edit_base_branch, baseBranch),
        onBack = {
            if (!state.isSubmitting) onDismiss()
        },
        backEnabled = !state.isSubmitting,
        interceptBackExit = state.hasUnsavedChanges,
        navigationContentDescription = stringResource(R.string.repo_back_cd),
        navigationEnabled = !state.isSubmitting,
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
                if (isCreate) {
                    LitHubOutlinedTextField(
                        value = state.path,
                        onValueChange = onPathChange,
                        enabled = !state.isSubmitting,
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
                            text = state.path,
                            style = LitHubMonoMetaTextStyle,
                            color = if (isDelete) extended.coral else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Monospaced text editor (CREATE & EDIT) or Delete confirmation note
                if (isDelete) {
                    Text(
                        text = stringResource(R.string.repo_code_edit_delete_warning, baseBranch),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LitHubOutlinedTextField(
                        value = state.content,
                        onValueChange = onContentChange,
                        enabled = !state.isSubmitting,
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

                // Commit message
                LitHubOutlinedTextField(
                    value = state.commitMessage,
                    onValueChange = onCommitMessageChange,
                    enabled = !state.isSubmitting,
                    singleLine = true,
                    label = { Text(stringResource(R.string.repo_code_edit_commit_message_label)) },
                    placeholder = {
                        Text(
                            when (state.mode) {
                                FileEditMode.CREATE -> stringResource(R.string.repo_code_edit_commit_placeholder_create)
                                FileEditMode.EDIT ->
                                    stringResource(
                                        R.string.repo_code_edit_commit_placeholder_update,
                                        state.path.substringAfterLast('/'),
                                    )
                                FileEditMode.DELETE ->
                                    stringResource(
                                        R.string.repo_code_edit_commit_placeholder_delete,
                                        state.path.substringAfterLast('/'),
                                    )
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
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
                    LitHubOutlinedTextField(
                        value = state.newBranchName,
                        onValueChange = onNewBranchNameChange,
                        enabled = !state.isSubmitting,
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
                    LitHubOutlinedTextField(
                        value = state.prTitle,
                        onValueChange = onPrTitleChange,
                        enabled = !state.isSubmitting,
                        singleLine = true,
                        label = { Text(stringResource(R.string.repo_code_edit_pr_title_label)) },
                        placeholder = { Text(stringResource(R.string.repo_code_edit_pr_title_placeholder)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LitHubOutlinedTextField(
                        value = state.prBody,
                        onValueChange = onPrBodyChange,
                        enabled = !state.isSubmitting,
                        minLines = 2,
                        maxLines = 4,
                        label = { Text(stringResource(R.string.repo_code_edit_pr_description_label)) },
                        modifier = Modifier.fillMaxWidth(),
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
