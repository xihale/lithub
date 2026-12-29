package com.lithub.android.feature.pr

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconActionButton
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubSearchField
import com.lithub.android.core.designsystem.component.litHubMinTouchTarget
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.TransferableRepo
import kotlinx.collections.immutable.ImmutableList
import com.lithub.android.core.designsystem.R as DesignSystemR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransferIssueBottomSheet(
    owner: String,
    issueNumber: Int,
    repos: ImmutableList<TransferableRepo>,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    selectedRepoId: String?,
    createMissingLabels: Boolean,
    isTransferring: Boolean,
    onSelectRepo: (String) -> Unit,
    onCreateMissingLabelsChange: (Boolean) -> Unit,
    onRetry: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var searchQuery by rememberSaveable(owner, issueNumber) { mutableStateOf("") }
    val filteredRepos = remember(repos, searchQuery) { filterTransferableRepos(repos = repos, query = searchQuery) }
    val selectedRepo = remember(repos, selectedRepoId) { repos.firstOrNull { it.id == selectedRepoId } }
    var showConfirmDialog by rememberSaveable(owner, issueNumber) { mutableStateOf(false) }

    LitHubModalBottomSheet(
        onDismissRequest = { if (!isTransferring) onDismiss() },
        sheetState = sheetState,
        dismissEnabled = !isTransferring,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            TransferIssueHeader(owner, issueNumber, isTransferring, onDismiss)
            TransferIssueSearchField(searchQuery, !isTransferring) { searchQuery = it }
            LitHubHairlineDivider()
            TransferIssueRepoList(
                owner = owner,
                repos = filteredRepos,
                hasSearchQuery = searchQuery.isNotBlank(),
                isLoading = isLoading,
                errorMessage = errorMessage,
                selectedRepoId = selectedRepoId,
                isTransferring = isTransferring,
                onClearSearch = { searchQuery = "" },
                onSelectRepo = onSelectRepo,
                onRetry = onRetry,
            )
            LitHubHairlineDivider()
            TransferCreateLabelsToggleRow(createMissingLabels, !isTransferring, onCreateMissingLabelsChange)
            LitHubHairlineDivider()
            TransferIssueActionBar(
                canConfirm = selectedRepo != null && !isLoading && !isTransferring,
                isTransferring = isTransferring,
                onCancel = onDismiss,
                onConfirm = { showConfirmDialog = true },
            )
        }
    }

    TransferIssueConfirmDialog(
        showDialog = showConfirmDialog,
        issueNumber = issueNumber,
        destinationFullName = selectedRepo?.fullName,
        isTransferring = isTransferring,
        onConfirm = onConfirm,
        onDismiss = { showConfirmDialog = false },
    )
}

@Composable
private fun TransferIssueConfirmDialog(
    showDialog: Boolean,
    issueNumber: Int,
    destinationFullName: String?,
    isTransferring: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var wasTransferringInDialog by remember { mutableStateOf(false) }
    LaunchedEffect(showDialog, isTransferring) {
        when {
            !showDialog -> wasTransferringInDialog = false
            isTransferring -> wasTransferringInDialog = true
            wasTransferringInDialog -> {
                wasTransferringInDialog = false
                onDismiss()
            }
        }
    }
    if (!showDialog || destinationFullName == null) return
    LitHubDestructiveConfirmDialog(
        title = stringResource(R.string.pr_transfer_confirm_title),
        message = stringResource(R.string.pr_transfer_confirm_message, issueNumber, destinationFullName),
        confirmLabel = stringResource(R.string.pr_transfer_confirm),
        dismissLabel = stringResource(R.string.pr_transfer_cancel),
        isLoading = isTransferring,
        onConfirm = onConfirm,
        onDismiss = { if (!isTransferring) onDismiss() },
    )
}

@Composable
private fun TransferIssueHeader(
    owner: String,
    issueNumber: Int,
    isTransferring: Boolean,
    onDismiss: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.pr_transfer_issue),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        LitHubIconActionButton(
            onClick = onDismiss,
            imageVector = LitHubIcons.Close,
            contentDescription = stringResource(R.string.pr_transfer_close_cd),
            enabled = !isTransferring,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(
        text = stringResource(R.string.pr_transfer_issue_helper, issueNumber, owner),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    )
}

@Composable
private fun TransferIssueSearchField(
    query: String,
    enabled: Boolean,
    onQueryChange: (String) -> Unit,
) {
    LitHubSearchField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = stringResource(R.string.pr_transfer_search_placeholder),
        enabled = enabled,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
    )
}

@Composable
private fun TransferIssueRepoList(
    owner: String,
    repos: List<TransferableRepo>,
    hasSearchQuery: Boolean,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    selectedRepoId: String?,
    isTransferring: Boolean,
    onClearSearch: () -> Unit,
    onSelectRepo: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when {
        isLoading ->
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp).padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        errorMessage != null ->
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                LitHubErrorState(
                    error = errorMessage,
                    retryLabel = stringResource(R.string.pr_transfer_retry),
                    onRetry = onRetry,
                )
            }
        repos.isEmpty() ->
            TransferIssueEmptyBox(
                owner = owner,
                hasSearchQuery = hasSearchQuery,
                onClearSearch = onClearSearch,
            )
        else -> {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 300.dp),
            ) {
                itemsIndexed(
                    items = repos,
                    key = { _, repo -> repo.id },
                    contentType = { _, _ -> "transfer_repo" },
                ) { index, repo ->
                    TransferRepoRow(
                        repo = repo,
                        isSelected = repo.id == selectedRepoId,
                        enabled = !isTransferring,
                        onClick = { onSelectRepo(repo.id) },
                    )
                    if (index < repos.lastIndex) {
                        LitHubHairlineDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferIssueEmptyBox(
    owner: String,
    hasSearchQuery: Boolean,
    onClearSearch: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        LitHubEmptyState(
            title =
                stringResource(
                    if (hasSearchQuery) {
                        R.string.pr_transfer_empty_search_title
                    } else {
                        R.string.pr_transfer_empty_title
                    },
                ),
            subtitle =
                if (hasSearchQuery) {
                    stringResource(R.string.pr_transfer_empty_search_subtitle)
                } else {
                    stringResource(R.string.pr_transfer_empty_subtitle, owner)
                },
            icon = LitHubIcons.Folder,
            actionLabel =
                if (hasSearchQuery) {
                    stringResource(DesignSystemR.string.designsystem_search_clear_cd)
                } else {
                    null
                },
            onAction = if (hasSearchQuery) onClearSearch else null,
        )
    }
}

@Composable
private fun TransferRepoRow(
    repo: TransferableRepo,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .litHubMinTouchTarget()
                .background(
                    if (isSelected) {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ).clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = repo.fullName,
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (repo.description.isNotBlank()) {
                Text(
                    text = repo.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isSelected) {
            Icon(
                imageVector = LitHubIcons.CheckCircle,
                contentDescription = stringResource(R.string.pr_transfer_selected_cd),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun TransferCreateLabelsToggleRow(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .litHubMinTouchTarget()
                .clickable(enabled = enabled) { onCheckedChange(!checked) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.pr_transfer_create_missing_labels),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun TransferIssueActionBar(
    canConfirm: Boolean,
    isTransferring: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TextButton(
            onClick = onCancel,
            enabled = !isTransferring,
        ) {
            Text(
                text = stringResource(R.string.pr_transfer_cancel),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(
            onClick = onConfirm,
            enabled = canConfirm,
            shape = LitHubControlShape,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        ) {
            if (isTransferring) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(
                    text = stringResource(R.string.pr_transfer_confirm),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

internal fun filterTransferableRepos(
    repos: List<TransferableRepo>,
    query: String,
): List<TransferableRepo> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return repos
    return repos.filter { repo ->
        repo.fullName.contains(trimmed, ignoreCase = true) ||
            repo.description.contains(trimmed, ignoreCase = true)
    }
}
