package com.lithub.android.feature.inbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLiveRegionText
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPresetRowActions
import com.lithub.android.core.designsystem.component.rememberLitHubUnsavedDraftGuard
import com.lithub.android.core.designsystem.component.rememberSyncedTextFieldState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.SavedInboxFilter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal data class InboxFilterEditorDraft(
    val editingId: Long = 0L,
    val initialName: String = "",
    val baseFilter: InboxFilter = InboxFilter.ALL,
    val repoFullName: String? = null,
    val reason: NotificationReason? = null,
    val searchQuery: String = "",
) {
    fun hasUnsavedChanges(
        name: String,
        baseFilter: InboxFilter,
        selectedRepo: String?,
        selectedReason: NotificationReason?,
        searchQuery: String,
    ): Boolean =
        name != initialName ||
            baseFilter != this.baseFilter ||
            selectedRepo != repoFullName ||
            selectedReason != reason ||
            searchQuery != this.searchQuery
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManageInboxFiltersSheet(
    savedFilters: ImmutableList<SavedInboxFilter>,
    activePresetId: Long?,
    onSelectPreset: (SavedInboxFilter) -> Unit,
    onCreateNew: () -> Unit,
    onEditPreset: (SavedInboxFilter) -> Unit,
    onMovePreset: (presetId: Long, moveUp: Boolean) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var pendingDeletePresetId by rememberSaveable { mutableStateOf<Long?>(null) }

    LitHubModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.inbox_filter_saved_sheet_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(
                    onClick = onCreateNew,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.inbox_filter_new_action),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }

            LitHubHairlineDivider(startIndent = 0.dp)

            if (savedFilters.isEmpty()) {
                Text(
                    text = stringResource(R.string.inbox_filter_empty_saved),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    itemsIndexed(
                        items = savedFilters,
                        key = { _, preset -> preset.id },
                    ) { index, preset ->
                        val isActive = preset.id == activePresetId
                        val criteriaSummary = formatPresetCriteriaSummary(preset)
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectPreset(preset)
                                        onDismiss()
                                    }.padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = preset.name,
                                        style =
                                            MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                        color =
                                            if (isActive) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (isActive) {
                                        Surface(
                                            shape = LitHubControlShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.inbox_filter_active_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                if (criteriaSummary.isNotEmpty()) {
                                    Text(
                                        text = criteriaSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            LitHubPresetRowActions(
                                canMoveUp = index > 0,
                                canMoveDown = index < savedFilters.lastIndex,
                                onMoveUp = { onMovePreset(preset.id, true) },
                                onMoveDown = { onMovePreset(preset.id, false) },
                                moveUpContentDescription = stringResource(R.string.inbox_filter_move_up_cd),
                                moveDownContentDescription = stringResource(R.string.inbox_filter_move_down_cd),
                                onEdit = { onEditPreset(preset) },
                                editContentDescription = stringResource(R.string.inbox_filter_edit_cd),
                                onDelete = { pendingDeletePresetId = preset.id },
                                deleteContentDescription = stringResource(R.string.inbox_filter_delete_cd),
                                reorderIconSize = 18.dp,
                                actionIconSize = 18.dp,
                            )
                        }
                        if (index < savedFilters.lastIndex) {
                            LitHubHairlineDivider(startIndent = 20.dp)
                        }
                    }
                }
            }
        }
    }

    val pendingDelete = savedFilters.firstOrNull { it.id == pendingDeletePresetId }
    if (pendingDelete != null) {
        LitHubDestructiveConfirmDialog(
            title = stringResource(R.string.inbox_filter_delete_dialog_title),
            message = stringResource(R.string.inbox_filter_delete_dialog_message, pendingDelete.name),
            confirmLabel = stringResource(R.string.inbox_action_delete),
            dismissLabel = stringResource(R.string.inbox_action_cancel),
            onConfirm = {
                pendingDeletePresetId = null
                onDeletePreset(pendingDelete.id)
            },
            onDismiss = { pendingDeletePresetId = null },
        )
    }
}

private val InboxFilterSaver: Saver<InboxFilter, String> =
    Saver(
        save = { it.name },
        restore = { saved -> InboxFilter.entries.firstOrNull { it.name == saved } ?: InboxFilter.ALL },
    )

private val NullableNotificationReasonSaver: Saver<NotificationReason?, String> =
    Saver(
        save = { it?.name.orEmpty() },
        restore = { saved -> NotificationReason.entries.firstOrNull { it.name == saved } },
    )

@Composable
internal fun SaveInboxFilterDialog(
    draft: InboxFilterEditorDraft,
    availableRepos: ImmutableList<String>,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        baseFilter: InboxFilter,
        repoFullName: String?,
        reason: NotificationReason?,
        searchQuery: String,
        editingId: Long,
    ) -> Unit,
) {
    var name by rememberSaveable(draft.editingId, draft.initialName) { mutableStateOf(draft.initialName) }
    var baseFilter by rememberSaveable(draft.editingId, draft.baseFilter, stateSaver = InboxFilterSaver) {
        mutableStateOf(draft.baseFilter)
    }
    var selectedRepo by rememberSaveable(draft.editingId, draft.repoFullName) { mutableStateOf(draft.repoFullName) }
    var selectedReason by rememberSaveable(
        draft.editingId,
        draft.reason,
        stateSaver = NullableNotificationReasonSaver,
    ) {
        mutableStateOf(draft.reason)
    }
    var searchQuery by rememberSaveable(draft.editingId, draft.searchQuery) { mutableStateOf(draft.searchQuery) }

    val repoOptions =
        remember(availableRepos, selectedRepo) {
            buildList {
                availableRepos.forEach(::add)
                val current = selectedRepo
                if (!current.isNullOrBlank() && current !in this) {
                    add(current)
                }
            }.toImmutableList()
        }

    val normalizedName = SavedInboxFilter.normalizeName(name)
    val isNameBlank = normalizedName.isEmpty()
    val isNameTooLong = normalizedName.length > SavedInboxFilter.MAX_NAME_LENGTH
    val hasCriteria =
        SavedInboxFilter.hasActiveCriteria(
            baseFilterKey = baseFilter.name,
            repoFullName = selectedRepo,
            reason = selectedReason,
            searchQuery = searchQuery,
        )
    val canSave = !isNameBlank && !isNameTooLong && hasCriteria
    val guard =
        rememberLitHubUnsavedDraftGuard(
            hasUnsavedChanges =
                draft.hasUnsavedChanges(
                    name = name,
                    baseFilter = baseFilter,
                    selectedRepo = selectedRepo,
                    selectedReason = selectedReason,
                    searchQuery = searchQuery,
                ),
            onConfirmExit = onDismiss,
            interceptSystemBack = false,
        )

    LitHubAlertDialog(
        onDismissRequest = guard::requestExit,
        title = {
            Text(
                text =
                    stringResource(
                        if (draft.editingId > 0L) {
                            R.string.inbox_filter_dialog_edit_title
                        } else {
                            R.string.inbox_filter_dialog_create_title
                        },
                    ),
            )
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val nameState =
                    rememberSyncedTextFieldState(
                        value = name,
                        onValueChange = { name = it },
                    )
                LitHubOutlinedTextField(
                    state = nameState,
                    inputTransformation =
                        InputTransformation.maxLengthReject(
                            SavedInboxFilter.MAX_NAME_LENGTH + FILTER_NAME_INPUT_OVERFLOW,
                        ),
                    label = { Text(stringResource(R.string.inbox_filter_name_label)) },
                    placeholder = { Text(stringResource(R.string.inbox_filter_name_placeholder)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    isError = isNameTooLong,
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text =
                                    when {
                                        isNameTooLong ->
                                            stringResource(
                                                R.string.inbox_filter_name_error_length,
                                                SavedInboxFilter.MAX_NAME_LENGTH,
                                            )
                                        isNameBlank -> stringResource(R.string.inbox_filter_name_error_blank)
                                        else -> ""
                                    },
                            )
                            Text(
                                text = "${normalizedName.length}/${SavedInboxFilter.MAX_NAME_LENGTH}",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.inbox_filter_base_tab_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InboxFilter.entries.forEach { filter ->
                            LitHubFilterChip(
                                selected = baseFilter == filter,
                                onClick = { baseFilter = filter },
                                label = { Text(filter.localizedLabel(), maxLines = 1) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (repoOptions.isNotEmpty()) {
                        InboxRepositoryFilterChip(
                            availableRepos = repoOptions,
                            selectedRepo = selectedRepo,
                            onSelectRepo = { selectedRepo = it },
                            maxLabelWidth = 120.dp,
                        )
                    }

                    InboxReasonFilterChip(
                        selectedReason = selectedReason,
                        onSelectReason = { selectedReason = it },
                        maxLabelWidth = 120.dp,
                    )
                }

                val searchQueryState =
                    rememberSyncedTextFieldState(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                    )
                LitHubOutlinedTextField(
                    state = searchQueryState,
                    label = { Text(stringResource(R.string.inbox_filter_search_label)) },
                    placeholder = { Text(stringResource(R.string.inbox_filter_search_placeholder)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!hasCriteria) {
                    LitHubLiveRegionText(
                        text = stringResource(R.string.inbox_filter_criteria_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    onSave(
                        normalizedName,
                        baseFilter,
                        selectedRepo,
                        selectedReason,
                        searchQuery.trim(),
                        draft.editingId,
                    )
                    onDismiss()
                },
            ) {
                Text(stringResource(R.string.inbox_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = guard::requestExit) {
                Text(stringResource(R.string.inbox_action_cancel))
            }
        },
    )
}

@Composable
private fun formatPresetCriteriaSummary(preset: SavedInboxFilter): String {
    val parts =
        buildList {
            val baseFilter = InboxFilter.fromStorageKey(preset.baseFilterKey)
            if (baseFilter != InboxFilter.ALL) {
                add(baseFilter.localizedLabel())
            }
            preset.repoFullName?.takeIf(String::isNotBlank)?.let(::add)
            preset.reason?.let { add(it.localizedFilterLabel()) }
            preset.searchQuery
                .trim()
                .takeIf(String::isNotEmpty)
                ?.let { add("\"$it\"") }
        }
    return parts.joinToString(" · ")
}

private const val FILTER_NAME_INPUT_OVERFLOW = 10
