package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser

internal sealed interface TriageOptionsFetchResult {
    data class Labels(
        val items: List<RepoLabel>,
    ) : TriageOptionsFetchResult

    data class Assignees(
        val items: List<SimpleUser>,
    ) : TriageOptionsFetchResult

    data class Milestones(
        val items: List<RepoMilestone>,
    ) : TriageOptionsFetchResult

    data class Failure(
        val error: GitHubError,
    ) : TriageOptionsFetchResult
}

internal fun hasLoadedTriageOptions(
    kind: TriagePickerKind,
    labels: List<RepoLabel>,
    assignees: List<SimpleUser>,
    milestones: List<RepoMilestone>,
): Boolean =
    when (kind) {
        TriagePickerKind.LABELS -> labels.isNotEmpty()
        TriagePickerKind.ASSIGNEES, TriagePickerKind.REVIEWERS -> assignees.isNotEmpty()
        TriagePickerKind.MILESTONE -> milestones.isNotEmpty()
    }

internal suspend fun fetchTriageOptions(
    repository: LitHubRepository,
    owner: String,
    repo: String,
    kind: TriagePickerKind,
): TriageOptionsFetchResult =
    when (kind) {
        TriagePickerKind.LABELS ->
            repository.getRepoLabels(owner, repo).fold(
                onSuccess = { TriageOptionsFetchResult.Labels(it) },
                onFailure = { TriageOptionsFetchResult.Failure(GitHubErrorFormatter.classify(it)) },
            )

        TriagePickerKind.ASSIGNEES, TriagePickerKind.REVIEWERS ->
            repository.getRepoAssignees(owner, repo).fold(
                onSuccess = { TriageOptionsFetchResult.Assignees(it) },
                onFailure = { TriageOptionsFetchResult.Failure(GitHubErrorFormatter.classify(it)) },
            )

        TriagePickerKind.MILESTONE ->
            repository.getRepoMilestones(owner, repo).fold(
                onSuccess = { TriageOptionsFetchResult.Milestones(it) },
                onFailure = { TriageOptionsFetchResult.Failure(GitHubErrorFormatter.classify(it)) },
            )
    }
