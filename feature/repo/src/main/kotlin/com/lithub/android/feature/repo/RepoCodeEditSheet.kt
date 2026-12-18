package com.lithub.android.feature.repo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme

@OptIn(ExperimentalMaterial3Api::class)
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
) {
    if (!state.isOpen) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = LitHubTheme.extendedColors
    val isDelete = state.mode == FileEditMode.DELETE
    val isCreate = state.mode == FileEditMode.CREATE
    val titleText = when (state.mode) {
        FileEditMode.CREATE -> "New file"
        FileEditMode.EDIT -> "Edit file"
        FileEditMode.DELETE -> "Delete file"
    }
    val submitLabel = when {
        state.commitTarget == FileCommitTarget.NEW_BRANCH_PR && isDelete -> "Delete & open PR"
        state.commitTarget == FileCommitTarget.NEW_BRANCH_PR -> "Commit & open PR"
        isDelete -> "Delete file"
        isCreate -> "Create & commit"
        else -> "Commit changes"
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!state.isSubmitting) onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Base branch: $baseBranch",
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !state.isSubmitting,
                ) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Path input (editable for CREATE, read-only badge for EDIT/DELETE)
                if (isCreate) {
                    OutlinedTextField(
                        value = state.path,
                        onValueChange = onPathChange,
                        enabled = !state.isSubmitting,
                        singleLine = true,
                        label = { Text("File path") },
                        placeholder = { Text("path/to/file.kt") },
                        textStyle = LitHubCodeTextStyle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isDelete) extended.coralContainer.copy(alpha = 0.45f)
                                else extended.surfaceInset,
                            )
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
                        text = "This will remove the file in a new commit. You can commit directly to $baseBranch or open a pull request from a new branch.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    OutlinedTextField(
                        value = state.content,
                        onValueChange = onContentChange,
                        enabled = !state.isSubmitting,
                        label = { Text("File content") },
                        placeholder = { Text("Enter file contents...") },
                        textStyle = LitHubCodeTextStyle,
                        minLines = 8,
                        maxLines = 18,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp),
                    )
                }

                // Commit message
                OutlinedTextField(
                    value = state.commitMessage,
                    onValueChange = onCommitMessageChange,
                    enabled = !state.isSubmitting,
                    singleLine = true,
                    label = { Text("Commit message") },
                    placeholder = {
                        Text(
                            when (state.mode) {
                                FileEditMode.CREATE -> "Create file"
                                FileEditMode.EDIT -> "Update ${state.path.substringAfterLast('/')}"
                                FileEditMode.DELETE -> "Delete ${state.path.substringAfterLast('/')}"
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                // Target branch selector: direct commit vs new branch & PR
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Commit target",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = state.commitTarget == FileCommitTarget.DIRECT,
                            onClick = { onCommitTargetChange(FileCommitTarget.DIRECT) },
                            enabled = !state.isSubmitting,
                            label = {
                                Text(
                                    text = "Direct ($baseBranch)",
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
                        FilterChip(
                            selected = state.commitTarget == FileCommitTarget.NEW_BRANCH_PR,
                            onClick = { onCommitTargetChange(FileCommitTarget.NEW_BRANCH_PR) },
                            enabled = !state.isSubmitting,
                            label = { Text("New branch & PR", maxLines = 1) },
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
                    OutlinedTextField(
                        value = state.newBranchName,
                        onValueChange = onNewBranchNameChange,
                        enabled = !state.isSubmitting,
                        singleLine = true,
                        label = { Text("New branch name") },
                        placeholder = { Text("patch-1234") },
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
                    OutlinedTextField(
                        value = state.prTitle,
                        onValueChange = onPrTitleChange,
                        enabled = !state.isSubmitting,
                        singleLine = true,
                        label = { Text("Pull request title") },
                        placeholder = { Text("Defaults to commit message") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.prBody,
                        onValueChange = onPrBodyChange,
                        enabled = !state.isSubmitting,
                        minLines = 2,
                        maxLines = 4,
                        label = { Text("Pull request description (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (state.errorMessage != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !state.isSubmitting,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = onSubmit,
                    enabled = !state.isSubmitting,
                    colors = if (isDelete) {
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
}
