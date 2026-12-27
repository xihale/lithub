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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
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
) {
    val sheetState =
        rememberBottomSheetState(
            SheetValue.Hidden,
            setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            TriagePickerHeader(
                title = title,
                primaryActionLabel = primaryActionLabel,
                primaryActionEnabled = primaryActionEnabled,
                isPrimaryActionLoading = isPrimaryActionLoading,
                onPrimaryAction = onPrimaryAction,
            )

            when {
                isLoading -> TriagePickerLoadingState()
                errorMessage != null -> TriagePickerErrorState(errorMessage = errorMessage, onRetry = onRetry)
                else -> TriagePickerList(content = content)
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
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
private fun TriagePickerErrorState(
    errorMessage: GitHubError,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = errorMessage.asString(),
            style = MaterialTheme.typography.bodyMedium,
            color = LitHubTheme.extendedColors.coral,
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.designsystem_triage_action_retry))
        }
    }
}

@Composable
private fun TriagePickerList(content: LitHubTriagePickerContent) {
    LazyColumn(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
    ) {
        when (content) {
            is LitHubTriagePickerContent.Labels -> triageLabelItems(content)
            is LitHubTriagePickerContent.Users -> triageUserItems(content)
            is LitHubTriagePickerContent.Milestones -> triageMilestoneItems(content)
        }
    }
}

private fun LazyListScope.triageLabelItems(content: LitHubTriagePickerContent.Labels) {
    if (content.availableLabels.isEmpty()) {
        item(key = "empty-labels", contentType = "triage_empty") {
            TriageEmptyRow(stringResource(R.string.designsystem_triage_empty_labels))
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

private fun LazyListScope.triageUserItems(content: LitHubTriagePickerContent.Users) {
    if (content.showTeamSections) {
        triageReviewerItems(content)
        return
    }
    if (content.availableUsers.isEmpty()) {
        item(key = "empty-users", contentType = "triage_empty") {
            TriageEmptyRow(stringResource(R.string.designsystem_triage_empty_users))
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

private fun LazyListScope.triageReviewerItems(content: LitHubTriagePickerContent.Users) {
    if (content.availableTeams.isEmpty() && content.availableUsers.isEmpty()) {
        item(key = "empty-reviewers", contentType = "triage_empty") {
            TriageEmptyRow(stringResource(R.string.designsystem_triage_empty_reviewers))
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

private fun LazyListScope.triageMilestoneItems(content: LitHubTriagePickerContent.Milestones) {
    item(key = "clear-milestone", contentType = "triage_clear_milestone") {
        TriageNoMilestoneRow(
            isSelected = content.selectedMilestoneNumber == null,
            onClick = { content.onSelectMilestone(null) },
        )
    }
    if (content.availableMilestones.isEmpty()) {
        item(key = "empty-milestones", contentType = "triage_empty") {
            TriageEmptyRow(stringResource(R.string.designsystem_triage_empty_milestones))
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
