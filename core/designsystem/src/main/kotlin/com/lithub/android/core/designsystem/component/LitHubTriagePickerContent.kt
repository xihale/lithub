package com.lithub.android.core.designsystem.component

import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser

sealed interface LitHubTriagePickerContent {
    data class Labels(
        val availableLabels: List<RepoLabel>,
        val selectedLabels: Set<String>,
        val onToggleLabel: (String) -> Unit,
    ) : LitHubTriagePickerContent

    data class Users(
        val availableUsers: List<SimpleUser>,
        val selectedUsers: Set<String>,
        val onToggleUser: (String) -> Unit,
        val availableTeams: List<OrgTeamSummary> = emptyList(),
        val selectedTeams: Set<String> = emptySet(),
        val onToggleTeam: (String) -> Unit = {},
        val showTeamSections: Boolean = false,
    ) : LitHubTriagePickerContent

    data class Milestones(
        val availableMilestones: List<RepoMilestone>,
        val selectedMilestoneNumber: Int?,
        val onSelectMilestone: (Int?) -> Unit,
    ) : LitHubTriagePickerContent
}
