package com.lithub.android.core.designsystem.component

import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser

sealed interface LitHubTriagePickerContent {
    fun pickerKindKey(): String

    fun hasAvailableOptions(): Boolean

    fun filterByQuery(query: String): LitHubTriagePickerContent

    data class Labels(
        val availableLabels: List<RepoLabel>,
        val selectedLabels: Set<String>,
        val onToggleLabel: (String) -> Unit,
    ) : LitHubTriagePickerContent {
        override fun pickerKindKey(): String = "labels"

        override fun hasAvailableOptions(): Boolean = availableLabels.isNotEmpty()

        override fun filterByQuery(query: String): LitHubTriagePickerContent {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return this
            return copy(
                availableLabels =
                    availableLabels.filter { label ->
                        label.name.contains(trimmed, ignoreCase = true) ||
                            label.description.contains(trimmed, ignoreCase = true)
                    },
            )
        }
    }

    data class Users(
        val availableUsers: List<SimpleUser>,
        val selectedUsers: Set<String>,
        val onToggleUser: (String) -> Unit,
        val availableTeams: List<OrgTeamSummary> = emptyList(),
        val selectedTeams: Set<String> = emptySet(),
        val onToggleTeam: (String) -> Unit = {},
        val showTeamSections: Boolean = false,
    ) : LitHubTriagePickerContent {
        override fun pickerKindKey(): String = if (showTeamSections) "reviewers" else "users"

        override fun hasAvailableOptions(): Boolean =
            if (showTeamSections) {
                availableTeams.isNotEmpty() || availableUsers.isNotEmpty()
            } else {
                availableUsers.isNotEmpty()
            }

        override fun filterByQuery(query: String): LitHubTriagePickerContent {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return this
            return copy(
                availableUsers =
                    availableUsers.filter { user ->
                        user.login.contains(trimmed, ignoreCase = true)
                    },
                availableTeams =
                    availableTeams.filter { team ->
                        team.name.contains(trimmed, ignoreCase = true) ||
                            team.slug.contains(trimmed, ignoreCase = true)
                    },
            )
        }
    }

    data class Milestones(
        val availableMilestones: List<RepoMilestone>,
        val selectedMilestoneNumber: Int?,
        val onSelectMilestone: (Int?) -> Unit,
    ) : LitHubTriagePickerContent {
        override fun pickerKindKey(): String = "milestones"

        override fun hasAvailableOptions(): Boolean = availableMilestones.isNotEmpty()

        override fun filterByQuery(query: String): LitHubTriagePickerContent {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return this
            return copy(
                availableMilestones =
                    availableMilestones.filter { milestone ->
                        milestone.title.contains(trimmed, ignoreCase = true)
                    },
            )
        }
    }
}
