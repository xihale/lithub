package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal sealed interface TriageOptionsFetchResult {
    data class Labels(
        val items: List<RepoLabel>,
    ) : TriageOptionsFetchResult

    data class Assignees(
        val items: List<SimpleUser>,
    ) : TriageOptionsFetchResult

    data class Reviewers(
        val users: List<SimpleUser>,
        val teams: List<OrgTeamSummary>,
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
    orgTeamsLoaded: Boolean = false,
): Boolean =
    when (kind) {
        TriagePickerKind.LABELS -> labels.isNotEmpty()
        TriagePickerKind.ASSIGNEES -> assignees.isNotEmpty()
        TriagePickerKind.REVIEWERS -> assignees.isNotEmpty() && orgTeamsLoaded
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

        TriagePickerKind.ASSIGNEES ->
            repository.getRepoAssignees(owner, repo).fold(
                onSuccess = { TriageOptionsFetchResult.Assignees(it) },
                onFailure = { TriageOptionsFetchResult.Failure(GitHubErrorFormatter.classify(it)) },
            )

        TriagePickerKind.REVIEWERS -> fetchReviewerOptions(repository, owner, repo)

        TriagePickerKind.MILESTONE ->
            repository.getRepoMilestones(owner, repo).fold(
                onSuccess = { TriageOptionsFetchResult.Milestones(it) },
                onFailure = { TriageOptionsFetchResult.Failure(GitHubErrorFormatter.classify(it)) },
            )
    }

private suspend fun fetchReviewerOptions(
    repository: LitHubRepository,
    owner: String,
    repo: String,
): TriageOptionsFetchResult =
    coroutineScope {
        val assigneesDeferred = async { repository.getRepoAssignees(owner, repo) }
        val teamsDeferred = async { repository.getOrgTeams(owner) }
        val assigneesResult = assigneesDeferred.await()
        val teamsResult = teamsDeferred.await()
        assigneesResult.fold(
            onSuccess = { users ->
                teamsResult.fold(
                    onSuccess = { teams -> TriageOptionsFetchResult.Reviewers(users = users, teams = teams) },
                    onFailure = { error ->
                        val statusCode = GitHubErrorFormatter.httpStatusCode(error)
                        if (statusCode == 403 || statusCode == 404 || error is UnsupportedOperationException) {
                            TriageOptionsFetchResult.Reviewers(users = users, teams = emptyList())
                        } else {
                            TriageOptionsFetchResult.Failure(GitHubErrorFormatter.classify(error))
                        }
                    },
                )
            },
            onFailure = { TriageOptionsFetchResult.Failure(GitHubErrorFormatter.classify(it)) },
        )
    }
