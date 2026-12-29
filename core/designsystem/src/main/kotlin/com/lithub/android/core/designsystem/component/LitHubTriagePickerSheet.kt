package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.model.GitHubError

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LitHubTriagePickerSheet(
    title: String,
    primaryActionLabel: String,
    content: LitHubTriagePickerContent,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    onRetry: () -> Unit,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    primaryActionEnabled: Boolean = !isLoading,
    isPrimaryActionLoading: Boolean = false,
    shouldInterceptDismiss: () -> Boolean = { false },
) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var searchQuery by remember(content.pickerKindKey()) { mutableStateOf("") }
    val showSearchField = !isLoading && errorMessage == null && content.hasAvailableOptions()
    val filteredContent = remember(content, searchQuery) { content.filterByQuery(searchQuery) }
    val hasActiveFilter = searchQuery.isNotBlank()

    LitHubModalBottomSheet(
        onDismissRequest = { if (!isPrimaryActionLoading) onDismiss() },
        modifier = modifier,
        sheetState = sheetState,
        dismissEnabled = !isPrimaryActionLoading,
        shouldInterceptDismiss = shouldInterceptDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            TriagePickerHeader(
                title = title,
                primaryActionLabel = primaryActionLabel,
                primaryActionEnabled = primaryActionEnabled,
                isPrimaryActionLoading = isPrimaryActionLoading,
                onPrimaryAction = onPrimaryAction,
            )
            if (showSearchField) {
                TriagePickerSearchField(content, searchQuery, !isPrimaryActionLoading) { searchQuery = it }
            }
            when {
                isLoading -> TriagePickerLoadingState()
                errorMessage != null ->
                    LitHubErrorState(
                        error = errorMessage,
                        retryLabel = stringResource(R.string.designsystem_triage_action_retry),
                        onRetry = onRetry,
                    )
                else -> TriagePickerList(filteredContent, hasActiveFilter) { searchQuery = "" }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun TriagePickerSearchField(
    content: LitHubTriagePickerContent,
    query: String,
    enabled: Boolean,
    onQueryChange: (String) -> Unit,
) {
    val placeholderRes =
        when (content) {
            is LitHubTriagePickerContent.Labels -> R.string.designsystem_triage_search_labels_placeholder
            is LitHubTriagePickerContent.Users ->
                if (content.showTeamSections) {
                    R.string.designsystem_triage_search_reviewers_placeholder
                } else {
                    R.string.designsystem_triage_search_users_placeholder
                }
            is LitHubTriagePickerContent.Milestones -> R.string.designsystem_triage_search_milestones_placeholder
        }
    LitHubSearchField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = stringResource(placeholderRes),
        enabled = enabled,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
    )
}

@Composable
private fun TriagePickerHeader(
    title: String,
    primaryActionLabel: String,
    primaryActionEnabled: Boolean,
    isPrimaryActionLoading: Boolean,
    onPrimaryAction: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Button(
            onClick = onPrimaryAction,
            enabled = primaryActionEnabled,
            shape = LitHubControlShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        ) {
            if (isPrimaryActionLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(primaryActionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun TriagePickerLoadingState() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            strokeWidth = 2.dp,
        )
    }
}

@Composable
private fun TriagePickerList(
    content: LitHubTriagePickerContent,
    hasActiveFilter: Boolean,
    onClearFilter: () -> Unit,
) {
    LazyColumn(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
    ) {
        when (content) {
            is LitHubTriagePickerContent.Labels -> triageLabelItems(content, hasActiveFilter, onClearFilter)
            is LitHubTriagePickerContent.Users -> triageUserItems(content, hasActiveFilter, onClearFilter)
            is LitHubTriagePickerContent.Milestones -> triageMilestoneItems(content, hasActiveFilter, onClearFilter)
        }
    }
}

private fun LazyListScope.triageLabelItems(
    content: LitHubTriagePickerContent.Labels,
    hasActiveFilter: Boolean,
    onClearFilter: () -> Unit,
) {
    if (content.availableLabels.isEmpty()) {
        item(key = "empty-labels", contentType = "triage_empty") {
            if (hasActiveFilter) {
                TriageNoMatchEmptyState(
                    titleRes = R.string.designsystem_triage_no_match_labels,
                    icon = LitHubIcons.LocalOffer,
                    onClearFilter = onClearFilter,
                )
            } else {
                LitHubEmptyState(
                    title = stringResource(R.string.designsystem_triage_empty_labels),
                    icon = LitHubIcons.LocalOffer,
                )
            }
        }
    } else {
        items(
            items = content.availableLabels,
            key = { it.name },
            contentType = { "triage_label" },
        ) { label ->
            TriageLabelRow(
                label = label,
                isSelected = label.name in content.selectedLabels,
                onClick = { content.onToggleLabel(label.name) },
            )
        }
    }
}

private fun LazyListScope.triageUserItems(
    content: LitHubTriagePickerContent.Users,
    hasActiveFilter: Boolean,
    onClearFilter: () -> Unit,
) {
    if (content.showTeamSections) {
        triageReviewerItems(content, hasActiveFilter, onClearFilter)
        return
    }
    if (content.availableUsers.isEmpty()) {
        item(key = "empty-users", contentType = "triage_empty") {
            if (hasActiveFilter) {
                TriageNoMatchEmptyState(
                    titleRes = R.string.designsystem_triage_no_match_users,
                    icon = LitHubIcons.Person,
                    onClearFilter = onClearFilter,
                )
            } else {
                LitHubEmptyState(
                    title = stringResource(R.string.designsystem_triage_empty_users),
                    icon = LitHubIcons.Person,
                )
            }
        }
    } else {
        items(
            items = content.availableUsers,
            key = { it.login },
            contentType = { "triage_user" },
        ) { user ->
            TriageUserRow(
                user = user,
                isSelected = user.login in content.selectedUsers,
                onClick = { content.onToggleUser(user.login) },
            )
        }
    }
}

private fun LazyListScope.triageReviewerItems(
    content: LitHubTriagePickerContent.Users,
    hasActiveFilter: Boolean,
    onClearFilter: () -> Unit,
) {
    if (content.availableTeams.isEmpty() && content.availableUsers.isEmpty()) {
        item(key = "empty-reviewers", contentType = "triage_empty") {
            if (hasActiveFilter) {
                TriageNoMatchEmptyState(
                    titleRes = R.string.designsystem_triage_no_match_reviewers,
                    icon = LitHubIcons.Group,
                    onClearFilter = onClearFilter,
                )
            } else {
                LitHubEmptyState(
                    title = stringResource(R.string.designsystem_triage_empty_reviewers),
                    icon = LitHubIcons.Group,
                )
            }
        }
        return
    }
    if (content.availableTeams.isNotEmpty()) {
        item(key = "section-teams", contentType = "triage_section_header") {
            TriagePickerSectionHeader(title = stringResource(R.string.designsystem_triage_section_teams))
        }
        items(
            items = content.availableTeams,
            key = { "team-${it.slug}" },
            contentType = { "triage_team" },
        ) { team ->
            TriageTeamRow(
                team = team,
                isSelected = team.slug in content.selectedTeams,
                onClick = { content.onToggleTeam(team.slug) },
            )
        }
        if (content.availableUsers.isNotEmpty()) {
            item(key = "section-divider", contentType = "triage_section_divider") {
                LitHubHairlineDivider(modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
    if (content.availableUsers.isNotEmpty()) {
        item(key = "section-people", contentType = "triage_section_header") {
            TriagePickerSectionHeader(title = stringResource(R.string.designsystem_triage_section_people))
        }
        items(
            items = content.availableUsers,
            key = { "user-${it.login}" },
            contentType = { "triage_user" },
        ) { user ->
            TriageUserRow(
                user = user,
                isSelected = user.login in content.selectedUsers,
                onClick = { content.onToggleUser(user.login) },
            )
        }
    }
}

private fun LazyListScope.triageMilestoneItems(
    content: LitHubTriagePickerContent.Milestones,
    hasActiveFilter: Boolean,
    onClearFilter: () -> Unit,
) {
    if (!hasActiveFilter) {
        item(key = "clear-milestone", contentType = "triage_clear_milestone") {
            TriageNoMilestoneRow(
                isSelected = content.selectedMilestoneNumber == null,
                onClick = { content.onSelectMilestone(null) },
            )
        }
    }
    if (content.availableMilestones.isEmpty()) {
        item(key = "empty-milestones", contentType = "triage_empty") {
            if (hasActiveFilter) {
                TriageNoMatchEmptyState(
                    titleRes = R.string.designsystem_triage_no_match_milestones,
                    icon = LitHubIcons.Inbox,
                    onClearFilter = onClearFilter,
                )
            } else {
                LitHubEmptyState(
                    title = stringResource(R.string.designsystem_triage_empty_milestones),
                    icon = LitHubIcons.Inbox,
                )
            }
        }
    } else {
        items(
            items = content.availableMilestones,
            key = { it.number },
            contentType = { "triage_milestone" },
        ) { milestone ->
            TriageMilestoneRow(
                milestone = milestone,
                isSelected = content.selectedMilestoneNumber == milestone.number,
                onClick = { content.onSelectMilestone(milestone.number) },
            )
        }
    }
}

@Composable
private fun TriageNoMatchEmptyState(
    titleRes: Int,
    icon: ImageVector,
    onClearFilter: () -> Unit,
) {
    LitHubEmptyState(
        title = stringResource(titleRes),
        subtitle = stringResource(R.string.designsystem_triage_no_match_subtitle),
        icon = icon,
        actionLabel = stringResource(R.string.designsystem_triage_clear_filter),
        onAction = onClearFilter,
    )
}
