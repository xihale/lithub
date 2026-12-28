package com.lithub.android.feature.repo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.UpdateRepoSettingsRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class RepoSettingsUiState(
    val owner: String = "",
    val repo: String = "",
    val settings: RepoSettings? = null,
    val branches: ImmutableList<RepoBranchItem> = persistentListOf(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasLoaded: Boolean = false,
    val savingField: String? = null,
    val errorMessage: GitHubError? = null,
) {
    val isSaving: Boolean get() = savingField != null
}

@HiltViewModel
class RepoSettingsViewModel
    @Inject
    constructor(
        private val repository: LitHubRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(RepoSettingsUiState())
        val uiState: StateFlow<RepoSettingsUiState> = _uiState.asStateFlow()

        private var loadJob: Job? = null

        fun bind(
            owner: String,
            repo: String,
        ) {
            val current = _uiState.value
            if (current.owner.equals(owner, ignoreCase = true) &&
                current.repo.equals(repo, ignoreCase = true) &&
                (current.isLoading || current.hasLoaded)
            ) {
                return
            }
            loadJob?.cancel()
            _uiState.value =
                RepoSettingsUiState(
                    owner = owner,
                    repo = repo,
                    isLoading = true,
                )
            loadSettings(owner, repo)
        }

        fun refresh() {
            val state = _uiState.value
            if (state.owner.isBlank() || state.repo.isBlank()) return
            loadJob?.cancel()
            loadSettings(state.owner, state.repo, isRefresh = state.settings != null)
        }

        private fun loadSettings(
            owner: String,
            repo: String,
            isRefresh: Boolean = false,
        ) {
            loadJob =
                viewModelScope.launch {
                    _uiState.update {
                        it.copy(
                            isLoading = !isRefresh,
                            isRefreshing = isRefresh,
                            errorMessage = if (isRefresh) it.errorMessage else null,
                        )
                    }
                    val (settingsResult, branchesResult) =
                        coroutineScope {
                            val settingsDeferred = async { repository.getRepoSettings(owner, repo) }
                            val branchesDeferred = async { repository.getRepoBranches(owner, repo) }
                            settingsDeferred.await() to branchesDeferred.await()
                        }
                    if (!_uiState.value.owner.equals(owner, ignoreCase = true) ||
                        !_uiState.value.repo.equals(repo, ignoreCase = true)
                    ) {
                        return@launch
                    }
                    val branches = branchesResult.getOrDefault(_uiState.value.branches).toImmutableList()
                    settingsResult.fold(
                        onSuccess = { settings ->
                            _uiState.update {
                                it.copy(
                                    settings = settings,
                                    branches = branches,
                                    isLoading = false,
                                    isRefreshing = false,
                                    hasLoaded = true,
                                    errorMessage = null,
                                )
                            }
                        },
                        onFailure = { error ->
                            _uiState.update {
                                it.copy(
                                    branches = branches,
                                    isLoading = false,
                                    isRefreshing = false,
                                    hasLoaded = true,
                                    errorMessage = GitHubErrorFormatter.classify(error),
                                )
                            }
                        },
                    )
                }
        }

        fun updateSetting(
            fieldKey: String,
            request: UpdateRepoSettingsRequest,
            successMessage: String,
            onComplete: (Boolean, String?, GitHubError?, RepoSettings?) -> Unit,
        ) {
            val state = _uiState.value
            val owner = state.owner
            val repo = state.repo
            if (owner.isBlank() || repo.isBlank() || state.isSaving) return
            viewModelScope.launch {
                _uiState.update { it.copy(savingField = fieldKey) }
                val result = repository.updateRepoSettings(owner, repo, request)
                result.fold(
                    onSuccess = { updated ->
                        _uiState.update {
                            it.copy(
                                settings = updated,
                                savingField = null,
                            )
                        }
                        onComplete(true, successMessage, null, updated)
                    },
                    onFailure = { error ->
                        _uiState.update { it.copy(savingField = null) }
                        onComplete(false, null, GitHubErrorFormatter.classify(error), null)
                    },
                )
            }
        }

        fun updateTopics(
            rawTopics: String,
            onComplete: (Boolean, GitHubError?, List<String>?) -> Unit,
        ) {
            val state = _uiState.value
            val owner = state.owner
            val repo = state.repo
            if (owner.isBlank() || repo.isBlank() || state.isSaving) return
            val topics =
                rawTopics
                    .split(',', ' ', '\n')
                    .map { it.trim().lowercase() }
                    .filter { it.isNotEmpty() }
                    .distinct()
            viewModelScope.launch {
                _uiState.update { it.copy(savingField = FIELD_TOPICS) }
                val result = repository.updateRepoTopics(owner, repo, topics)
                result.fold(
                    onSuccess = { updatedTopics ->
                        _uiState.update { current ->
                            current.copy(
                                settings = current.settings?.copy(topics = updatedTopics),
                                savingField = null,
                            )
                        }
                        onComplete(true, null, updatedTopics)
                    },
                    onFailure = { error ->
                        _uiState.update { it.copy(savingField = null) }
                        onComplete(false, GitHubErrorFormatter.classify(error), null)
                    },
                )
            }
        }

        companion object {
            const val FIELD_DESCRIPTION = "description"
            const val FIELD_HOMEPAGE = "homepage"
            const val FIELD_TOPICS = "topics"
            const val FIELD_DEFAULT_BRANCH = "default_branch"
            const val FIELD_ISSUES = "has_issues"
            const val FIELD_WIKI = "has_wiki"
            const val FIELD_DISCUSSIONS = "has_discussions"
            const val FIELD_PROJECTS = "has_projects"
            const val FIELD_TEMPLATE = "is_template"
            const val FIELD_MERGE_COMMIT = "allow_merge_commit"
            const val FIELD_SQUASH_MERGE = "allow_squash_merge"
            const val FIELD_REBASE_MERGE = "allow_rebase_merge"
            const val FIELD_DELETE_BRANCH = "delete_branch_on_merge"
            const val FIELD_VISIBILITY = "private"
            const val FIELD_ARCHIVE = "archived"
        }
    }

@Composable
fun RepoSettingsScreen(
    owner: String,
    repo: String,
    onDismiss: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onRepoSettingsUpdated: (newDefaultBranch: String?, newTopics: List<String>?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RepoSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(owner, repo) {
        viewModel.bind(owner, repo)
    }

    var showDescriptionDialog by rememberSaveable { mutableStateOf(false) }
    var showHomepageDialog by rememberSaveable { mutableStateOf(false) }
    var showTopicsDialog by rememberSaveable { mutableStateOf(false) }
    var showBranchPickerDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDefaultBranch by rememberSaveable { mutableStateOf<String?>(null) }
    var showVisibilityConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showArchiveConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val settings = uiState.settings
    val context = androidx.compose.ui.platform.LocalContext.current
    val topicsUpdatedMessage = stringResource(R.string.repo_settings_topics_updated)
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val settingsUrl = "${GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)}/$owner/$repo/settings"

    fun applySetting(
        fieldKey: String,
        request: UpdateRepoSettingsRequest,
        successMessage: String,
    ) {
        viewModel.updateSetting(
            fieldKey = fieldKey,
            request = request,
            successMessage = successMessage,
        ) { success, message, error, updated ->
            onShowMessage(message ?: error?.resolve(context).orEmpty())
            if (success) {
                onRepoSettingsUpdated(
                    request.defaultBranch?.takeIf { it.isNotBlank() }
                        ?: updated?.defaultBranch?.takeIf { request.defaultBranch != null },
                    null,
                )
            }
        }
    }

    RepoSubpageScaffold(
        title = "Settings",
        subtitle = "$owner/$repo",
        onBack = onDismiss,
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = modifier,
        actions = {
            IconButton(
                onClick = viewModel::refresh,
                enabled = !uiState.isLoading && !uiState.isRefreshing && !uiState.isSaving,
            ) {
                Icon(
                    imageVector = LitHubIcons.Sync,
                    contentDescription = "Refresh settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) { _ ->
        when {
            uiState.isLoading && settings == null -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = navBarBottom + 24.dp),
                ) {
                    item { LitHubListSkeleton(itemCount = 6) }
                }
            }

            settings == null -> {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LitHubErrorState(
                        title = "Settings unavailable",
                        error = uiState.errorMessage ?: GitHubError.Unknown,
                        onRetry = viewModel::refresh,
                    )
                }
            }

            else -> {
                val editable = !settings.isArchived && !uiState.isSaving
                val extended = LitHubTheme.extendedColors

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = navBarBottom + 28.dp),
                ) {
                    val refreshError = uiState.errorMessage
                    if (refreshError != null) {
                        item(key = "settings_refresh_error", contentType = "status_pill") {
                            LitHubInlineStatusPill(
                                message = refreshError.asString(),
                                onRetry = viewModel::refresh,
                                retryLabel = stringResource(R.string.repo_action_retry),
                            )
                        }
                    }

                    if (settings.isArchived) {
                        item(key = "archived_banner") {
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                shape = LitHubCardShape,
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                            ) {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "This repository is archived",
                                            style =
                                                MaterialTheme.typography.titleSmall
                                                    .copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Unarchive it in the Danger Zone below to edit settings.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // --- General ---
                    item(key = "section_general") {
                        RepoSettingsSectionLabel("General")
                        RepoSettingsGroupCard {
                            RepoSettingsValueRow(
                                icon = LitHubIcons.Edit,
                                title = "Description",
                                value = settings.description.ifBlank { "No description" },
                                isPlaceholder = settings.description.isBlank(),
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_DESCRIPTION,
                                enabled = editable,
                                onClick = { showDescriptionDialog = true },
                            )
                            RepoSettingsValueRow(
                                icon = LitHubIcons.Language,
                                title = "Homepage",
                                value = settings.homepage.ifBlank { "None" },
                                isPlaceholder = settings.homepage.isBlank(),
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_HOMEPAGE,
                                enabled = editable,
                                onClick = { showHomepageDialog = true },
                            )
                            RepoSettingsTopicsRow(
                                topics = settings.topics,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_TOPICS,
                                enabled = editable,
                                onClick = { showTopicsDialog = true },
                            )
                            RepoSettingsValueRow(
                                icon = LitHubIcons.AccountTree,
                                title = "Default branch",
                                value = settings.defaultBranch,
                                isMono = true,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_DEFAULT_BRANCH,
                                enabled = editable && uiState.branches.size > 1,
                                supportingNote = if (uiState.branches.size <= 1) "Only one branch exists" else null,
                                onClick = { showBranchPickerDialog = true },
                            )
                        }
                    }

                    // --- Features ---
                    item(key = "section_features") {
                        RepoSettingsSectionLabel("Features")
                        RepoSettingsGroupCard {
                            RepoSettingsToggleRow(
                                title = "Issues",
                                subtitle = "Track bugs, enhancements, and tasks",
                                checked = settings.hasIssues,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_ISSUES,
                                enabled = editable,
                                onCheckedChange = { checked ->
                                    applySetting(
                                        fieldKey = RepoSettingsViewModel.FIELD_ISSUES,
                                        request = UpdateRepoSettingsRequest(hasIssues = checked),
                                        successMessage = if (checked) "Issues enabled" else "Issues disabled",
                                    )
                                },
                            )
                            RepoSettingsToggleRow(
                                title = "Wiki",
                                subtitle = "Host documentation in a repository wiki",
                                checked = settings.hasWiki,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_WIKI,
                                enabled = editable,
                                onCheckedChange = { checked ->
                                    applySetting(
                                        fieldKey = RepoSettingsViewModel.FIELD_WIKI,
                                        request = UpdateRepoSettingsRequest(hasWiki = checked),
                                        successMessage = if (checked) "Wiki enabled" else "Wiki disabled",
                                    )
                                },
                            )
                            RepoSettingsToggleRow(
                                title = "Discussions",
                                subtitle = "Community Q&A and open-ended conversations",
                                checked = settings.hasDiscussions,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_DISCUSSIONS,
                                enabled = editable,
                                onCheckedChange = { checked ->
                                    applySetting(
                                        fieldKey = RepoSettingsViewModel.FIELD_DISCUSSIONS,
                                        request = UpdateRepoSettingsRequest(hasDiscussions = checked),
                                        successMessage = if (checked) "Discussions enabled" else "Discussions disabled",
                                    )
                                },
                            )
                            RepoSettingsToggleRow(
                                title = "Projects",
                                subtitle = "Organize issues and PRs on project boards",
                                checked = settings.hasProjects,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_PROJECTS,
                                enabled = editable,
                                onCheckedChange = { checked ->
                                    applySetting(
                                        fieldKey = RepoSettingsViewModel.FIELD_PROJECTS,
                                        request = UpdateRepoSettingsRequest(hasProjects = checked),
                                        successMessage = if (checked) "Projects enabled" else "Projects disabled",
                                    )
                                },
                            )
                            RepoSettingsToggleRow(
                                title = "Template repository",
                                subtitle = "Let others generate new repositories from this one",
                                checked = settings.isTemplate,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_TEMPLATE,
                                enabled = editable,
                                onCheckedChange = { checked ->
                                    applySetting(
                                        fieldKey = RepoSettingsViewModel.FIELD_TEMPLATE,
                                        request = UpdateRepoSettingsRequest(isTemplate = checked),
                                        successMessage =
                                            if (checked) {
                                                "Marked as template repository"
                                            } else {
                                                "Template repository disabled"
                                            },
                                    )
                                },
                            )
                        }
                    }

                    // --- Pull Requests ---
                    item(key = "section_pull_requests") {
                        val enabledMergeCount =
                            listOf(
                                settings.allowMergeCommit,
                                settings.allowSquashMerge,
                                settings.allowRebaseMerge,
                            ).count { it }

                        RepoSettingsSectionLabel("Pull Requests")
                        RepoSettingsGroupCard {
                            RepoSettingsToggleRow(
                                title = "Allow merge commits",
                                subtitle = "Add all commits from the head branch with a merge commit",
                                checked = settings.allowMergeCommit,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_MERGE_COMMIT,
                                enabled = editable,
                                onCheckedChange = { checked ->
                                    if (!checked && enabledMergeCount <= 1) {
                                        onShowMessage("At least one merge method must remain enabled")
                                    } else {
                                        applySetting(
                                            fieldKey = RepoSettingsViewModel.FIELD_MERGE_COMMIT,
                                            request = UpdateRepoSettingsRequest(allowMergeCommit = checked),
                                            successMessage =
                                                if (checked) "Merge commits enabled" else "Merge commits disabled",
                                        )
                                    }
                                },
                            )
                            RepoSettingsToggleRow(
                                title = "Allow squash merging",
                                subtitle = "Combine all commits from the head branch into a single commit",
                                checked = settings.allowSquashMerge,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_SQUASH_MERGE,
                                enabled = editable,
                                onCheckedChange = { checked ->
                                    if (!checked && enabledMergeCount <= 1) {
                                        onShowMessage("At least one merge method must remain enabled")
                                    } else {
                                        applySetting(
                                            fieldKey = RepoSettingsViewModel.FIELD_SQUASH_MERGE,
                                            request = UpdateRepoSettingsRequest(allowSquashMerge = checked),
                                            successMessage =
                                                if (checked) "Squash merging enabled" else "Squash merging disabled",
                                        )
                                    }
                                },
                            )
                            RepoSettingsToggleRow(
                                title = "Allow rebase merging",
                                subtitle = "Add all commits from the head branch onto the base branch",
                                checked = settings.allowRebaseMerge,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_REBASE_MERGE,
                                enabled = editable,
                                onCheckedChange = { checked ->
                                    if (!checked && enabledMergeCount <= 1) {
                                        onShowMessage("At least one merge method must remain enabled")
                                    } else {
                                        applySetting(
                                            fieldKey = RepoSettingsViewModel.FIELD_REBASE_MERGE,
                                            request = UpdateRepoSettingsRequest(allowRebaseMerge = checked),
                                            successMessage =
                                                if (checked) "Rebase merging enabled" else "Rebase merging disabled",
                                        )
                                    }
                                },
                            )
                            RepoSettingsToggleRow(
                                title = "Automatically delete head branches",
                                subtitle = "Deleted branches can still be restored after merging",
                                checked = settings.deleteBranchOnMerge,
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_DELETE_BRANCH,
                                enabled = editable,
                                onCheckedChange = { checked ->
                                    applySetting(
                                        fieldKey = RepoSettingsViewModel.FIELD_DELETE_BRANCH,
                                        request = UpdateRepoSettingsRequest(deleteBranchOnMerge = checked),
                                        successMessage =
                                            if (checked) {
                                                "Auto-delete head branches enabled"
                                            } else {
                                                "Auto-delete head branches disabled"
                                            },
                                    )
                                },
                            )
                        }
                    }

                    // --- Danger Zone ---
                    item(key = "section_danger") {
                        RepoSettingsSectionLabel(
                            title = "Danger Zone",
                            color = extended.coral,
                        )
                        RepoSettingsGroupCard(
                            borderColor = extended.coral.copy(alpha = 0.45f),
                        ) {
                            RepoSettingsDangerRow(
                                icon = if (settings.isPrivate) LitHubIcons.VisibilityOff else LitHubIcons.Visibility,
                                title = "Change repository visibility",
                                subtitle =
                                    if (settings.isPrivate) {
                                        "Currently private · Make public"
                                    } else {
                                        "Currently public · Make private"
                                    },
                                actionLabel = if (settings.isPrivate) "Make public" else "Make private",
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_VISIBILITY,
                                enabled = editable,
                                onClick = { showVisibilityConfirmDialog = true },
                            )
                            RepoSettingsDangerRow(
                                icon = LitHubIcons.ErrorOutline,
                                title =
                                    if (settings.isArchived) "Unarchive this repository" else "Archive this repository",
                                subtitle =
                                    if (settings.isArchived) {
                                        "Restore write access to code, issues, and pull requests"
                                    } else {
                                        "Mark this repository as read-only"
                                    },
                                actionLabel = if (settings.isArchived) "Unarchive" else "Archive",
                                isSaving = uiState.savingField == RepoSettingsViewModel.FIELD_ARCHIVE,
                                enabled = !uiState.isSaving,
                                onClick = { showArchiveConfirmDialog = true },
                            )
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(role = Role.Button) { onOpenExternalUrl(settingsUrl) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "More settings on GitHub",
                                        style =
                                            MaterialTheme.typography.titleSmall
                                                .copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Manage collaborators, branch protection, or delete repository",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = LitHubIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = extended.textTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Dialogs ---
    if (showDescriptionDialog && settings != null) {
        RepoSettingsTextEditDialog(
            title = "Edit description",
            initialValue = settings.description,
            placeholder = "Short description of this repository",
            singleLine = false,
            onDismiss = { showDescriptionDialog = false },
            onSave = { newValue ->
                showDescriptionDialog = false
                applySetting(
                    fieldKey = RepoSettingsViewModel.FIELD_DESCRIPTION,
                    request = UpdateRepoSettingsRequest(description = newValue.trim()),
                    successMessage = "Description updated",
                )
            },
        )
    }

    if (showHomepageDialog && settings != null) {
        RepoSettingsTextEditDialog(
            title = "Edit homepage",
            initialValue = settings.homepage,
            placeholder = "https://example.com",
            singleLine = true,
            keyboardType = KeyboardType.Uri,
            onDismiss = { showHomepageDialog = false },
            onSave = { newValue ->
                showHomepageDialog = false
                applySetting(
                    fieldKey = RepoSettingsViewModel.FIELD_HOMEPAGE,
                    request = UpdateRepoSettingsRequest(homepage = newValue.trim()),
                    successMessage = "Homepage updated",
                )
            },
        )
    }

    if (showTopicsDialog && settings != null) {
        RepoSettingsTextEditDialog(
            title = "Edit topics",
            initialValue = settings.topics.joinToString(", "),
            placeholder = "android, kotlin, compose (comma or space separated)",
            singleLine = false,
            onDismiss = { showTopicsDialog = false },
            onSave = { rawTopics ->
                showTopicsDialog = false
                viewModel.updateTopics(rawTopics) { success, error, updatedTopics ->
                    onShowMessage(
                        if (success) {
                            topicsUpdatedMessage
                        } else {
                            error?.resolve(context).orEmpty()
                        },
                    )
                    if (success) {
                        onRepoSettingsUpdated(null, updatedTopics)
                    }
                }
            },
        )
    }

    if (showBranchPickerDialog && settings != null) {
        LitHubAlertDialog(
            onDismissRequest = { showBranchPickerDialog = false },
            title = { Text("Default branch") },
            text = {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                ) {
                    items(
                        items = uiState.branches,
                        key = { it.name },
                        contentType = { "branch_option" },
                    ) { branch ->
                        val isCurrent = branch.name == settings.defaultBranch
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBranchPickerDialog = false
                                        if (!isCurrent) {
                                            pendingDefaultBranch = branch.name
                                        }
                                    }.padding(horizontal = 4.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = branch.name,
                                style =
                                    LitHubMonoMetaTextStyle.copy(
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                color =
                                    if (isCurrent) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isCurrent) {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = "Current default branch",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBranchPickerDialog = false }) {
                    Text("Close")
                }
            },
        )
    }

    pendingDefaultBranch?.let { targetBranch ->
        LitHubAlertDialog(
            onDismissRequest = { pendingDefaultBranch = null },
            title = { Text("Switch default branch?") },
            text = {
                Text(
                    "Set \"$targetBranch\" as the default branch for $owner/$repo? Open pull requests and CI " +
                        "workflows targeting the old default branch may be affected.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDefaultBranch = null
                        applySetting(
                            fieldKey = RepoSettingsViewModel.FIELD_DEFAULT_BRANCH,
                            request = UpdateRepoSettingsRequest(defaultBranch = targetBranch),
                            successMessage = "Default branch switched to $targetBranch",
                        )
                    },
                ) {
                    Text("Switch")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDefaultBranch = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showVisibilityConfirmDialog && settings != null) {
        val nextPrivate = !settings.isPrivate
        LitHubDestructiveConfirmDialog(
            title = if (nextPrivate) "Make repository private?" else "Make repository public?",
            message =
                if (nextPrivate) {
                    "$owner/$repo will only be visible to you and collaborators with access. Existing stars " +
                        "and watchers may be affected."
                } else {
                    "$owner/$repo will become visible to anyone on the internet."
                },
            confirmLabel = if (nextPrivate) "Make private" else "Make public",
            onConfirm = {
                showVisibilityConfirmDialog = false
                applySetting(
                    fieldKey = RepoSettingsViewModel.FIELD_VISIBILITY,
                    request = UpdateRepoSettingsRequest(isPrivate = nextPrivate),
                    successMessage =
                        if (nextPrivate) "Repository is now private" else "Repository is now public",
                )
            },
            onDismiss = { showVisibilityConfirmDialog = false },
        )
    }

    if (showArchiveConfirmDialog && settings != null) {
        val nextArchived = !settings.isArchived
        LitHubDestructiveConfirmDialog(
            title = if (nextArchived) "Archive repository?" else "Unarchive repository?",
            message =
                if (nextArchived) {
                    "Archiving $owner/$repo makes it read-only for everyone. You can unarchive it again at any time."
                } else {
                    "Unarchiving $owner/$repo restores write access to code, issues, pull requests, and settings."
                },
            confirmLabel = if (nextArchived) "Archive" else "Unarchive",
            onConfirm = {
                showArchiveConfirmDialog = false
                applySetting(
                    fieldKey = RepoSettingsViewModel.FIELD_ARCHIVE,
                    request = UpdateRepoSettingsRequest(isArchived = nextArchived),
                    successMessage = if (nextArchived) "Repository archived" else "Repository unarchived",
                )
            },
            onDismiss = { showArchiveConfirmDialog = false },
        )
    }
}

@Composable
private fun RepoSettingsSectionLabel(
    title: String,
    color: Color? = null,
) {
    if (color == null) {
        LitHubSectionHeader(title = title)
    } else {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun RepoSettingsGroupCard(
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
private fun RepoSettingsValueRow(
    icon: ImageVector,
    title: String,
    value: String,
    isSaving: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    isPlaceholder: Boolean = false,
    isMono: Boolean = false,
    supportingNote: String? = null,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .alpha(if (enabled) 1f else 0.55f)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = if (isMono) LitHubMonoMetaTextStyle else MaterialTheme.typography.bodySmall,
                color = if (isPlaceholder) extended.textTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!supportingNote.isNullOrBlank()) {
                Text(
                    text = supportingNote,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 1,
                )
            }
        }
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = null,
                tint = extended.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun RepoSettingsTopicsRow(
    topics: List<String>,
    isSaving: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .alpha(if (enabled) 1f else 0.55f)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.LocalOffer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Topics",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            if (topics.isEmpty()) {
                Text(
                    text = "No topics",
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    topics.forEach { topic ->
                        LitHubStatusPill(
                            label = topic,
                            tone = LitHubStatusTone.NEUTRAL,
                        )
                    }
                }
            }
        }
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = null,
                tint = extended.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun RepoSettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    isSaving: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val handleCheckedChange: (Boolean) -> Unit = { next ->
        if (next) haptics.toggleOn() else haptics.toggleOff()
        onCheckedChange(next)
    }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .alpha(if (enabled) 1f else 0.55f)
                .toggleable(
                    value = checked,
                    enabled = enabled && !isSaving,
                    role = Role.Switch,
                    onValueChange = handleCheckedChange,
                ).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
            )
        } else {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun RepoSettingsDangerRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    isSaving: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 62.dp)
                .alpha(if (enabled) 1f else 0.55f)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = extended.coral,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
            )
        } else {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = extended.coral,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RepoSettingsTextEditDialog(
    title: String,
    initialValue: String,
    placeholder: String,
    singleLine: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LitHubOutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(placeholder) },
                singleLine = singleLine,
                maxLines = if (singleLine) 1 else 4,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onSave(text) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
