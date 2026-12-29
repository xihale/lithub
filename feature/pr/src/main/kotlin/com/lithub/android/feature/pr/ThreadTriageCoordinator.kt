package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class ThreadTriageState(
    val activeTriagePicker: TriagePickerKind? = null,
    val isLoadingTriageOptions: Boolean = false,
    val triageLoadError: GitHubError? = null,
    val isSavingTriage: Boolean = false,
    val repoLabels: List<RepoLabel> = emptyList(),
    val repoAssignees: List<SimpleUser> = emptyList(),
    val repoOrgTeams: List<OrgTeamSummary> = emptyList(),
    val orgTeamsLoaded: Boolean = false,
    val repoMilestones: List<RepoMilestone> = emptyList(),
    val triageSelectedLabels: Set<String> = emptySet(),
    val triageSelectedUsers: Set<String> = emptySet(),
    val triageSelectedTeams: Set<String> = emptySet(),
    val triageSelectedMilestoneNumber: Int? = null,
)

internal data class TriagePickerOpenRequest(
    val kind: TriagePickerKind,
    val owner: String,
    val repo: String,
    val initialLabels: Set<String>,
    val initialUsers: Set<String>,
    val initialTeams: Set<String> = emptySet(),
    val initialMilestoneNumber: Int?,
    val isActiveRepo: () -> Boolean,
)

internal data class TriageSaveRequest(
    val owner: String,
    val repo: String,
    val number: Int,
    val currentLabels: List<String>,
    val currentAssignees: List<String>,
    val currentMilestone: String?,
    val currentMilestoneNumber: Int?,
    val isActiveThread: () -> Boolean,
)

internal data class TriageSaveCallbacks(
    val onOptimisticLabels: (List<String>) -> Unit,
    val onLabelsSaved: (labels: List<String>, message: UiText) -> Unit,
    val onLabelsFailed: (previousLabels: List<String>, error: GitHubError) -> Unit,
    val onOptimisticAssignees: (List<String>) -> Unit,
    val onAssigneesSaved: (assignees: List<String>, message: UiText) -> Unit,
    val onAssigneesFailed: (previousAssignees: List<String>, error: GitHubError) -> Unit,
    val onOptimisticMilestone: (title: String?, number: Int?) -> Unit,
    val onMilestoneSaved: (title: String?, number: Int?, message: UiText) -> Unit,
    val onMilestoneFailed: (previousTitle: String?, previousNumber: Int?, error: GitHubError) -> Unit,
    val onSaveReviewers: (
        (
            selectedUsers: Set<String>,
            selectedTeams: Set<String>,
            setSaving: (Boolean) -> Unit,
            completePicker: () -> Unit,
        ) -> Unit
    )? = null,
)

internal class ThreadTriageCoordinator(
    private val repository: LitHubRepository,
    private val scope: CoroutineScope,
    private val onStateChanged: (ThreadTriageState) -> Unit = {},
) {
    private val _state = MutableStateFlow(ThreadTriageState())
    val state: StateFlow<ThreadTriageState> = _state.asStateFlow()

    private var triageLoadJob: Job? = null

    fun reset(preserveRepoCache: Boolean = false) {
        triageLoadJob?.cancel()
        updateTriageState(_state, onStateChanged) { current ->
            if (preserveRepoCache) {
                ThreadTriageState(
                    repoLabels = current.repoLabels,
                    repoAssignees = current.repoAssignees,
                    repoOrgTeams = current.repoOrgTeams,
                    orgTeamsLoaded = current.orgTeamsLoaded,
                    repoMilestones = current.repoMilestones,
                )
            } else {
                ThreadTriageState()
            }
        }
    }

    fun openPicker(request: TriagePickerOpenRequest) {
        updateTriageState(_state, onStateChanged) {
            it.copy(
                activeTriagePicker = request.kind,
                triageLoadError = null,
                triageSelectedLabels = request.initialLabels,
                triageSelectedUsers = request.initialUsers,
                triageSelectedTeams = request.initialTeams,
                triageSelectedMilestoneNumber = request.initialMilestoneNumber,
            )
        }
        loadOptionsIfNeeded(
            owner = request.owner,
            repo = request.repo,
            kind = request.kind,
            force = false,
            isActiveRepo = request.isActiveRepo,
        )
    }

    fun dismissPicker() {
        updateTriageState(_state, onStateChanged) {
            it.copy(
                activeTriagePicker = null,
                isLoadingTriageOptions = false,
                triageLoadError = null,
                isSavingTriage = false,
            )
        }
    }

    fun retryLoadOptions(
        owner: String,
        repo: String,
        isActiveRepo: () -> Boolean,
    ) {
        val kind = _state.value.activeTriagePicker ?: return
        loadOptionsIfNeeded(
            owner = owner,
            repo = repo,
            kind = kind,
            force = true,
            isActiveRepo = isActiveRepo,
        )
    }

    fun toggleLabel(name: String) {
        updateTriageState(_state, onStateChanged) { current ->
            val next =
                if (name in current.triageSelectedLabels) {
                    current.triageSelectedLabels - name
                } else {
                    current.triageSelectedLabels + name
                }
            current.copy(triageSelectedLabels = next)
        }
    }

    fun toggleUser(login: String) {
        updateTriageState(_state, onStateChanged) { current ->
            val next =
                if (login in current.triageSelectedUsers) {
                    current.triageSelectedUsers - login
                } else {
                    current.triageSelectedUsers + login
                }
            current.copy(triageSelectedUsers = next)
        }
    }

    fun toggleTeam(slug: String) {
        updateTriageState(_state, onStateChanged) { current ->
            val next =
                if (slug in current.triageSelectedTeams) {
                    current.triageSelectedTeams - slug
                } else {
                    current.triageSelectedTeams + slug
                }
            current.copy(triageSelectedTeams = next)
        }
    }

    fun selectMilestone(number: Int?) {
        updateTriageState(_state, onStateChanged) { it.copy(triageSelectedMilestoneNumber = number) }
    }

    fun saveSelection(
        request: TriageSaveRequest,
        callbacks: TriageSaveCallbacks,
    ) {
        val current = _state.value
        val kind = current.activeTriagePicker ?: return
        if (current.isSavingTriage || request.owner.isBlank() || request.repo.isBlank()) return

        val saveContext = TriageSaveContext(repository, scope, _state, onStateChanged)
        when (kind) {
            TriagePickerKind.LABELS ->
                saveLabelsSelection(saveContext, request, callbacks)

            TriagePickerKind.ASSIGNEES ->
                saveAssigneesSelection(saveContext, request, callbacks)

            TriagePickerKind.MILESTONE ->
                saveMilestoneSelection(saveContext, request, callbacks)

            TriagePickerKind.REVIEWERS -> {
                val reviewerHandler = callbacks.onSaveReviewers
                if (reviewerHandler != null) {
                    reviewerHandler(
                        current.triageSelectedUsers,
                        current.triageSelectedTeams,
                        { saving ->
                            updateTriageState(_state, onStateChanged) { it.copy(isSavingTriage = saving) }
                        },
                        {
                            updateTriageState(_state, onStateChanged) {
                                it.copy(isSavingTriage = false, activeTriagePicker = null)
                            }
                        },
                    )
                } else {
                    saveAssigneesSelection(saveContext, request, callbacks)
                }
            }
        }
    }

    private fun loadOptionsIfNeeded(
        owner: String,
        repo: String,
        kind: TriagePickerKind,
        force: Boolean,
        isActiveRepo: () -> Boolean,
    ) {
        if (owner.isBlank() || repo.isBlank()) return
        val current = _state.value
        val alreadyLoaded =
            hasLoadedTriageOptions(
                kind = kind,
                labels = current.repoLabels,
                assignees = current.repoAssignees,
                milestones = current.repoMilestones,
                orgTeamsLoaded = current.orgTeamsLoaded,
            )
        if (alreadyLoaded && !force) return

        triageLoadJob?.cancel()
        triageLoadJob =
            scope.launch {
                updateTriageState(_state, onStateChanged) {
                    it.copy(isLoadingTriageOptions = true, triageLoadError = null)
                }
                val result = fetchTriageOptions(repository, owner, repo, kind)
                if (!isActiveRepo()) return@launch
                updateTriageState(_state, onStateChanged) { state ->
                    applyTriageFetchResult(state, result)
                }
            }
    }
}

private fun applyTriageFetchResult(
    state: ThreadTriageState,
    result: TriageOptionsFetchResult,
): ThreadTriageState =
    when (result) {
        is TriageOptionsFetchResult.Labels ->
            state.copy(
                repoLabels = result.items,
                isLoadingTriageOptions = false,
            )

        is TriageOptionsFetchResult.Assignees ->
            state.copy(
                repoAssignees = result.items,
                isLoadingTriageOptions = false,
            )

        is TriageOptionsFetchResult.Reviewers ->
            state.copy(
                repoAssignees = result.users,
                repoOrgTeams = result.teams,
                orgTeamsLoaded = true,
                isLoadingTriageOptions = false,
            )

        is TriageOptionsFetchResult.Milestones ->
            state.copy(
                repoMilestones = result.items,
                isLoadingTriageOptions = false,
            )

        is TriageOptionsFetchResult.Failure ->
            state.copy(
                isLoadingTriageOptions = false,
                triageLoadError = result.error,
            )
    }

private class TriageSaveContext(
    val repository: LitHubRepository,
    val scope: CoroutineScope,
    val state: MutableStateFlow<ThreadTriageState>,
    val onStateChanged: (ThreadTriageState) -> Unit,
)

private fun saveLabelsSelection(
    context: TriageSaveContext,
    request: TriageSaveRequest,
    callbacks: TriageSaveCallbacks,
) {
    val nextLabels =
        context.state.value.triageSelectedLabels
            .toList()
    callbacks.onOptimisticLabels(nextLabels)
    updateTriageState(context.state, context.onStateChanged) { it.copy(isSavingTriage = true) }
    context.scope.launch {
        context.repository
            .setIssueLabels(request.owner, request.repo, request.number, nextLabels)
            .onSuccess { updated ->
                if (request.isActiveThread()) {
                    updateTriageState(context.state, context.onStateChanged) {
                        it.copy(isSavingTriage = false, activeTriagePicker = null)
                    }
                    callbacks.onLabelsSaved(
                        updated.map { it.name },
                        UiText.StringResource(R.string.pr_triage_labels_updated),
                    )
                }
            }.onFailure { error ->
                if (request.isActiveThread()) {
                    updateTriageState(context.state, context.onStateChanged) { it.copy(isSavingTriage = false) }
                    callbacks.onLabelsFailed(request.currentLabels, GitHubErrorFormatter.classify(error))
                }
            }
    }
}

private fun saveAssigneesSelection(
    context: TriageSaveContext,
    request: TriageSaveRequest,
    callbacks: TriageSaveCallbacks,
) {
    val nextAssignees =
        context.state.value.triageSelectedUsers
            .toList()
    callbacks.onOptimisticAssignees(nextAssignees)
    updateTriageState(context.state, context.onStateChanged) { it.copy(isSavingTriage = true) }
    context.scope.launch {
        context.repository
            .setIssueAssignees(request.owner, request.repo, request.number, nextAssignees)
            .onSuccess { updated ->
                if (request.isActiveThread()) {
                    updateTriageState(context.state, context.onStateChanged) {
                        it.copy(isSavingTriage = false, activeTriagePicker = null)
                    }
                    callbacks.onAssigneesSaved(
                        updated.assignees,
                        UiText.StringResource(R.string.pr_triage_assignees_updated),
                    )
                }
            }.onFailure { error ->
                if (request.isActiveThread()) {
                    updateTriageState(context.state, context.onStateChanged) { it.copy(isSavingTriage = false) }
                    callbacks.onAssigneesFailed(request.currentAssignees, GitHubErrorFormatter.classify(error))
                }
            }
    }
}

private fun saveMilestoneSelection(
    context: TriageSaveContext,
    request: TriageSaveRequest,
    callbacks: TriageSaveCallbacks,
) {
    val current = context.state.value
    val nextNumber = current.triageSelectedMilestoneNumber
    val nextTitle =
        nextNumber?.let { num ->
            current.repoMilestones.firstOrNull { it.number == num }?.title
        }
    callbacks.onOptimisticMilestone(nextTitle, nextNumber)
    updateTriageState(context.state, context.onStateChanged) { it.copy(isSavingTriage = true) }
    context.scope.launch {
        context.repository
            .setIssueMilestone(request.owner, request.repo, request.number, nextNumber)
            .onSuccess { updated ->
                if (request.isActiveThread()) {
                    updateTriageState(context.state, context.onStateChanged) {
                        it.copy(isSavingTriage = false, activeTriagePicker = null)
                    }
                    val message =
                        UiText.StringResource(
                            if (nextNumber == null) {
                                R.string.pr_triage_milestone_cleared
                            } else {
                                R.string.pr_triage_milestone_updated
                            },
                        )
                    callbacks.onMilestoneSaved(updated.milestone, updated.milestoneNumber, message)
                }
            }.onFailure { error ->
                if (request.isActiveThread()) {
                    updateTriageState(context.state, context.onStateChanged) { it.copy(isSavingTriage = false) }
                    callbacks.onMilestoneFailed(
                        request.currentMilestone,
                        request.currentMilestoneNumber,
                        GitHubErrorFormatter.classify(error),
                    )
                }
            }
    }
}

private inline fun updateTriageState(
    state: MutableStateFlow<ThreadTriageState>,
    onStateChanged: (ThreadTriageState) -> Unit,
    transform: (ThreadTriageState) -> ThreadTriageState,
) {
    var updated = state.value
    state.update { current ->
        transform(current).also { updated = it }
    }
    onStateChanged(updated)
}
