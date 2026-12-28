package com.lithub.android.feature.inbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPresetRowActions
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.SavedInboxFilter
import kotlinx.collections.immutable.ImmutableList

internal data class InboxFilterEditorDraft(
    val editingId: Long = 0L,
    val initialName: String = "",
    val baseFilter: InboxFilter = InboxFilter.ALL,
    val repoFullName: String? = null,
    val reason: NotificationReason? = null,
    val searchQuery: String = "",
)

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
                                            shape = RoundedCornerShape(4.dp),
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
        LitHubAlertDialog(
            onDismissRequest = { pendingDeletePresetId = null },
            title = { Text(stringResource(R.string.inbox_filter_delete_dialog_title)) },
            text = { Text(stringResource(R.string.inbox_filter_delete_dialog_message, pendingDelete.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeletePresetId = null
                        onDeletePreset(pendingDelete.id)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.inbox_action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePresetId = null }) {
                    Text(stringResource(R.string.inbox_action_cancel))
                }
            },
        )
    }
}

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
    var baseFilter by remember(draft.editingId, draft.baseFilter) { mutableStateOf(draft.baseFilter) }
    var selectedRepo by remember(draft.editingId, draft.repoFullName) { mutableStateOf(draft.repoFullName) }
    var selectedReason by remember(draft.editingId, draft.reason) { mutableStateOf(draft.reason) }
    var searchQuery by rememberSaveable(draft.editingId, draft.searchQuery) { mutableStateOf(draft.searchQuery) }
    var repoMenuExpanded by remember { mutableStateOf(false) }
    var reasonMenuExpanded by remember { mutableStateOf(false) }

    val repoOptions =
        remember(availableRepos, selectedRepo) {
            buildList {
                availableRepos.forEach(::add)
                val current = selectedRepo
                if (!current.isNullOrBlank() && current !in this) {
                    add(current)
                }
            }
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

    LitHubAlertDialog(
        onDismissRequest = onDismiss,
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
                val nameState = rememberTextFieldState(initialText = name)
                val currentName by rememberUpdatedState(name)
                LaunchedEffect(name) {
                    if (nameState.text.toString() != name) {
                        nameState.setTextAndPlaceCursorAtEnd(name)
                    }
                }
                LaunchedEffect(nameState) {
                    snapshotFlow { nameState.text.toString() }.collect { updated ->
                        if (updated != currentName) {
                            name = updated
                        }
                    }
                }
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
                        Box {
                            LitHubFilterChip(
                                selected = selectedRepo != null,
                                onClick = { repoMenuExpanded = true },
                                label = {
                                    Text(
                                        text =
                                            selectedRepo?.substringAfter('/')
                                                ?: stringResource(R.string.inbox_filter_repository),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 120.dp),
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = LitHubIcons.KeyboardArrowDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                            LitHubDropdownMenu(
                                expanded = repoMenuExpanded,
                                onDismissRequest = { repoMenuExpanded = false },
                            ) {
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.inbox_filter_all_repositories),
                                    onClick = {
                                        repoMenuExpanded = false
                                        selectedRepo = null
                                    },
                                )
                                repoOptions.forEach { repo ->
                                    LitHubDropdownMenuItem(
                                        text = repo,
                                        onClick = {
                                            repoMenuExpanded = false
                                            selectedRepo = repo
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Box {
                        LitHubFilterChip(
                            selected = selectedReason != null,
                            onClick = { reasonMenuExpanded = true },
                            label = {
                                Text(
                                    text =
                                        selectedReason?.localizedFilterLabel()
                                            ?: stringResource(R.string.inbox_filter_reason),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 120.dp),
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = LitHubIcons.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                        LitHubDropdownMenu(
                            expanded = reasonMenuExpanded,
                            onDismissRequest = { reasonMenuExpanded = false },
                        ) {
                            LitHubDropdownMenuItem(
                                text = stringResource(R.string.inbox_filter_all_reasons),
                                onClick = {
                                    reasonMenuExpanded = false
                                    selectedReason = null
                                },
                            )
                            NotificationReason.entries.forEach { reason ->
                                LitHubDropdownMenuItem(
                                    text = reason.localizedFilterLabel(),
                                    onClick = {
                                        reasonMenuExpanded = false
                                        selectedReason = reason
                                    },
                                )
                            }
                        }
                    }
                }

                val searchQueryState = rememberTextFieldState(initialText = searchQuery)
                val currentSearchQuery by rememberUpdatedState(searchQuery)
                LaunchedEffect(searchQuery) {
                    if (searchQueryState.text.toString() != searchQuery) {
                        searchQueryState.setTextAndPlaceCursorAtEnd(searchQuery)
                    }
                }
                LaunchedEffect(searchQueryState) {
                    snapshotFlow { searchQueryState.text.toString() }.collect { updated ->
                        if (updated != currentSearchQuery) {
                            searchQuery = updated
                        }
                    }
                }
                LitHubOutlinedTextField(
                    state = searchQueryState,
                    label = { Text(stringResource(R.string.inbox_filter_search_label)) },
                    placeholder = { Text(stringResource(R.string.inbox_filter_search_placeholder)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!hasCriteria) {
                    Text(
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
            TextButton(onClick = onDismiss) {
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
