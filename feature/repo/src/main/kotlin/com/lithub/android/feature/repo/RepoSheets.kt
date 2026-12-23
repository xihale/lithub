package com.lithub.android.feature.repo

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubTouchTargetClusterSpacing
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLabelChip
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
import com.lithub.android.core.designsystem.component.LocalImagePreviewer
import com.lithub.android.core.designsystem.component.MediaPreviewRequest
import com.lithub.android.core.designsystem.component.isImageFilePath
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubNumericTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.DownloadStatus
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseAsset
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContributor
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoWatchState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.model.UserStarList
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
private fun RepoMicroTag(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .clip(LitHubControlShape)
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun RepoSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(LitHubCodeShape)
            .background(extended.surfaceInset)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 42.dp)
                    .clip(LitHubControlShape)
                    .then(
                        if (selected) {
                            Modifier
                                .background(extended.cardSurface)
                                .border(0.5.dp, extended.cardBorder, LitHubControlShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp, horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// --- 1. Star Lists, Watch Options & Fork Confirmation Sheets ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StarListsSheet(
    repoFullName: String,
    state: RepoStarListsSheetState,
    onToggleList: (String) -> Unit,
    onCreateList: (name: String, description: String, isPrivate: Boolean) -> Unit,
    onDeleteList: (String) -> Unit = {},
    onSave: () -> Unit,
    onUnstar: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateForm by remember { mutableStateOf(false) }
    var newListName by remember { mutableStateOf("") }
    var newListDescription by remember { mutableStateOf("") }
    var newListPrivate by remember { mutableStateOf(false) }
    var listToDelete by remember { mutableStateOf<UserStarList?>(null) }
    val extended = LitHubTheme.extendedColors

    LitHubModalBottomSheet(
        onDismissRequest = { if (!state.isSaving) onDismiss() },
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.Star,
                    contentDescription = null,
                    tint = extended.amber,
                    modifier = Modifier.size(20.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Starred lists",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = repoFullName,
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = { showCreateForm = !showCreateForm },
                    enabled = !state.isSaving && !state.isCreatingList,
                ) {
                    Icon(
                        imageVector = if (showCreateForm) LitHubIcons.Close else LitHubIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showCreateForm) "Cancel" else "New list")
                }
            }

            Spacer(modifier = Modifier.size(8.dp))

            if (showCreateForm) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LitHubOutlinedTextField(
                        value = newListName,
                        onValueChange = { newListName = it },
                        label = { Text("List name") },
                        placeholder = { Text("e.g. Android, Reading, Inspiration") },
                        singleLine = true,
                        enabled = !state.isCreatingList,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LitHubOutlinedTextField(
                        value = newListDescription,
                        onValueChange = { newListDescription = it },
                        label = { Text("Description (optional)") },
                        singleLine = true,
                        enabled = !state.isCreatingList,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Private list",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Only visible to you",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = newListPrivate,
                            onCheckedChange = { newListPrivate = it },
                            enabled = !state.isCreatingList,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Button(
                            onClick = {
                                val name = newListName.trim()
                                if (name.isNotBlank()) {
                                    onCreateList(name, newListDescription.trim(), newListPrivate)
                                    newListName = ""
                                    newListDescription = ""
                                    newListPrivate = false
                                    showCreateForm = false
                                }
                            },
                            enabled = newListName.isNotBlank() && !state.isCreatingList,
                            shape = LitHubControlShape,
                        ) {
                            if (state.isCreatingList) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Create list")
                        }
                    }
                }
            }

            if (state.errorMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.errorCanRetry) {
                        TextButton(onClick = if (state.errorFromSave) onSave else onRetry) {
                            Text("Retry")
                        }
                    }
                }
            }

            when {
                state.isLoading && state.lists.isEmpty() -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Loading lists…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                state.lists.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "No lists yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Tap \"New list\" above to organize starred repositories into collections.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                    ) {
                        itemsIndexed(
                            items = state.lists,
                            key = { _, item -> item.id },
                            contentType = { _, _ -> "star_list_option" },
                        ) { index, list ->
                            val isSelected = list.id in state.selectedListIds
                            StarListOptionRow(
                                list = list,
                                isSelected = isSelected,
                                enabled = !state.isSaving && state.deletingListId == null,
                                isDeleting = state.deletingListId == list.id,
                                onClick = { onToggleList(list.id) },
                                onDeleteClick = { listToDelete = list },
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = onUnstar,
                    enabled = !state.isSaving,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(
                        imageVector = LitHubIcons.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Remove star")
                }

                Button(
                    onClick = if (state.hasListChanges) onSave else onDismiss,
                    enabled = !state.isSaving && !state.isCreatingList && state.deletingListId == null,
                    shape = LitHubControlShape,
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(if (state.hasListChanges) "Save" else "Done")
                }
            }
        }
    }

    val pendingDelete = listToDelete
    if (pendingDelete != null) {
        LitHubAlertDialog(
            onDismissRequest = { listToDelete = null },
            title = { Text("Delete star list?") },
            text = {
                Text("Delete \"${pendingDelete.name}\"? Repositories in this list will remain starred.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = pendingDelete.id
                        listToDelete = null
                        onDeleteList(id)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { listToDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun StarListOptionRow(
    list: UserStarList,
    isSelected: Boolean,
    enabled: Boolean,
    isDeleting: Boolean = false,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (isSelected) LitHubIcons.CheckCircle else LitHubIcons.RadioButtonUnchecked,
            contentDescription = if (isSelected) "Selected" else "Not selected",
            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = list.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (list.isPrivate) {
                    RepoMicroTag(
                        label = "Private",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (list.description.isNotBlank()) {
                Text(
                    text = list.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = "${list.itemsCount}",
            style = LitHubMetaTextStyle.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isDeleting) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
            )
        } else {
            LitHubIconButton(
                onClick = onDeleteClick,
                enabled = enabled,
            ) {
                Icon(
                    imageVector = LitHubIcons.DeleteOutline,
                    contentDescription = "Delete list ${list.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
internal fun ForkRepoSheet(
    repoFullName: String,
    repoName: String,
    hasForked: Boolean,
    isForking: Boolean,
    onConfirmFork: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    LitHubAlertDialog(
        onDismissRequest = { if (!isForking) onDismiss() },
        icon = {
            Icon(
                imageVector = LitHubIcons.CallSplit,
                contentDescription = null,
                tint = if (hasForked) extended.emerald else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        },
        title = {
            Text(
                text = "Fork $repoName",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Create a personal fork",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (hasForked) {
                        RepoMicroTag(
                            label = "Forked",
                            containerColor = extended.emerald.copy(alpha = 0.14f),
                            contentColor = extended.emerald,
                        )
                    }
                }
                Text(
                    text = "Create a copy of $repoFullName under your GitHub account so you can experiment freely or open pull requests.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmFork,
                enabled = !isForking,
                shape = LitHubControlShape,
            ) {
                if (isForking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (isForking) "Forking…" else "Fork")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isForking,
            ) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WatchOptionsSheet(
    repoFullName: String,
    currentState: RepoWatchState,
    onSelectState: (RepoWatchState) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Notifications",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = repoFullName,
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.size(12.dp))
            WatchOptionRow(
                icon = LitHubIcons.NotificationsNone,
                title = "Participating and @mentions",
                subtitle = "Only receive notifications from this repository when participating or @mentioned.",
                isSelected = currentState == RepoWatchState.NOT_WATCHING,
                onClick = { onSelectState(RepoWatchState.NOT_WATCHING) },
            )
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
            WatchOptionRow(
                icon = LitHubIcons.Visibility,
                title = "All Activity",
                subtitle = "Notified of all notifications on this repository.",
                isSelected = currentState == RepoWatchState.WATCHING,
                onClick = { onSelectState(RepoWatchState.WATCHING) },
            )
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
            WatchOptionRow(
                icon = LitHubIcons.VisibilityOff,
                title = "Ignore",
                subtitle = "Never be notified.",
                isSelected = currentState == RepoWatchState.IGNORING,
                onClick = { onSelectState(RepoWatchState.IGNORING) },
            )
        }
    }
}

@Composable
private fun WatchOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isSelected) {
            Icon(
                imageVector = LitHubIcons.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BranchTagSwitcherSheet(
    state: RepoBranchSheetState,
    activeBranch: String,
    defaultBranch: String,
    canManageBranches: Boolean = false,
    onSelectTab: (Int) -> Unit,
    onSelectRef: (String) -> Unit,
    onCreateBranch: (newBranchName: String, fromBranch: String) -> Unit = { _, _ -> },
    onDeleteBranch: (String) -> Unit = {},
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateBranchForm by remember { mutableStateOf(false) }
    var newBranchName by remember { mutableStateOf("") }
    var branchToDelete by remember { mutableStateOf<String?>(null) }

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Switch branch or tag",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (canManageBranches && state.selectedTab == 0) {
                    TextButton(
                        onClick = { showCreateBranchForm = !showCreateBranchForm },
                        enabled = !state.isMutatingBranch,
                    ) {
                        Icon(
                            imageVector = if (showCreateBranchForm) LitHubIcons.Close else LitHubIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (showCreateBranchForm) "Cancel" else "New branch")
                    }
                }
            }

            if (showCreateBranchForm && canManageBranches && state.selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LitHubOutlinedTextField(
                        value = newBranchName,
                        onValueChange = { newBranchName = it },
                        label = { Text("New branch name") },
                        placeholder = { Text("e.g. feature/my-change") },
                        supportingText = { Text("Branched from $activeBranch") },
                        singleLine = true,
                        enabled = !state.isMutatingBranch,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Button(
                            onClick = {
                                val trimmed = newBranchName.trim()
                                if (trimmed.isNotBlank()) {
                                    onCreateBranch(trimmed, activeBranch)
                                    newBranchName = ""
                                    showCreateBranchForm = false
                                }
                            },
                            enabled = newBranchName.isNotBlank() && !state.isMutatingBranch,
                            shape = LitHubControlShape,
                        ) {
                            if (state.isMutatingBranch) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Create branch")
                        }
                    }
                }
            }

            RepoSegmentedControl(
                options = listOf(
                    if (state.branches.isNotEmpty()) "Branches (${state.branches.size})" else "Branches",
                    if (state.tags.isNotEmpty()) "Tags (${state.tags.size})" else "Tags",
                ),
                selectedIndex = state.selectedTab,
                onSelect = onSelectTab,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            val isLoading = if (state.selectedTab == 0) state.isLoadingBranches else state.isLoadingTags
            val items = if (state.selectedTab == 0) state.branches else state.tags

            when {
                isLoading && items.isEmpty() -> {
                    LitHubListSkeleton(itemCount = 4)
                }

                state.errorMessage != null && items.isEmpty() -> {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        LitHubErrorState(
                            message = state.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                }

                items.isEmpty() -> {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        LitHubEmptyState(
                            title = if (state.selectedTab == 0) "No branches found" else "No tags found",
                            subtitle = if (state.selectedTab == 0) {
                                "This repository has no visible branches."
                            } else {
                                "No Git tags have been published yet."
                            },
                            icon = if (state.selectedTab == 0) LitHubIcons.AccountTree else LitHubIcons.LocalOffer,
                        )
                    }
                }

                else -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                        ) {
                            itemsIndexed(
                                items = items,
                                key = { _, item -> "${state.selectedTab}_${item.name}" },
                                contentType = { _, _ -> "branch_tag" },
                            ) { index, item ->
                                BranchTagRow(
                                    item = item,
                                    isTag = state.selectedTab == 1,
                                    isSelected = item.name == activeBranch,
                                    isDefault = state.selectedTab == 0 && item.name == defaultBranch,
                                    canDelete = canManageBranches &&
                                        state.selectedTab == 0 &&
                                        item.name != defaultBranch &&
                                        !item.isProtected,
                                    isDeleting = state.deletingBranchName == item.name,
                                    onClick = { onSelectRef(item.name) },
                                    onDeleteClick = { branchToDelete = item.name },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingDeleteBranch = branchToDelete
    if (pendingDeleteBranch != null) {
        LitHubAlertDialog(
            onDismissRequest = { branchToDelete = null },
            title = { Text("Delete branch?") },
            text = { Text("Delete branch \"$pendingDeleteBranch\" from this repository?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = pendingDeleteBranch
                        branchToDelete = null
                        onDeleteBranch(target)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { branchToDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun BranchTagRow(
    item: RepoBranchItem,
    isTag: Boolean,
    isSelected: Boolean,
    isDefault: Boolean,
    canDelete: Boolean = false,
    isDeleting: Boolean = false,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (isTag) LitHubIcons.LocalOffer else LitHubIcons.AccountTree,
            contentDescription = null,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isDefault) {
                    RepoMicroTag(
                        label = "Default",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                } else if (item.isProtected) {
                    RepoMicroTag(
                        label = "Protected",
                        containerColor = LitHubTheme.extendedColors.surfaceInset,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (item.sha.isNotBlank()) {
                Text(
                    text = item.sha.take(7),
                    style = LitHubMonoMetaTextStyle,
                    color = LitHubTheme.extendedColors.textTertiary,
                    maxLines = 1,
                )
            }
        }
        if (isSelected) {
            Icon(
                imageVector = LitHubIcons.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        if (canDelete) {
            if (isDeleting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                LitHubIconButton(
                    onClick = onDeleteClick,
                ) {
                    Icon(
                        imageVector = LitHubIcons.DeleteOutline,
                        contentDescription = "Delete branch ${item.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun EditTopicsDialog(
    initialTopics: List<String>,
    isSaving: Boolean,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var topicsInput by remember(initialTopics) {
        mutableStateOf(initialTopics.joinToString(", "))
    }
    LitHubAlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Edit repository topics") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter comma-separated topic names (lowercase letters, digits, hyphens).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LitHubOutlinedTextField(
                    value = topicsInput,
                    onValueChange = { topicsInput = it },
                    label = { Text("Topics") },
                    placeholder = { Text("android, kotlin, jetpack-compose") },
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = topicsInput
                        .split(",", " ", "\n")
                        .map { it.trim().lowercase() }
                        .filter { it.isNotBlank() }
                        .distinct()
                    onSave(parsed)
                },
                enabled = !isSaving,
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
            ) {
                Text("Cancel")
            }
        },
    )
}


// --- 3. Repo Issues & PRs Filter Bar + Repo Issues Sheet + New Issue Composer ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RepoListFilterBar(
    searchQuery: String,
    searchPlaceholder: String,
    labelFilter: String?,
    authorFilter: String?,
    sortOption: RepoIssueSort,
    availableLabels: List<RepoLabel>,
    isLoadingLabels: Boolean,
    hasActiveFilters: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onLabelFilterChange: (String?) -> Unit,
    onAuthorFilterChange: (String?) -> Unit,
    onSortOptionChange: (RepoIssueSort) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var showLabelSheet by remember { mutableStateOf(false) }
    var showAuthorDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        // Full-width flat search row directly on canvas (zero box margins, zero background fill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Search,
                contentDescription = null,
                tint = extended.textTertiary,
                modifier = Modifier.size(16.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = searchPlaceholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (searchQuery.isNotEmpty()) {
                LitHubIconButton(
                    onClick = { onSearchQueryChange("") },
                ) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        LitHubHairlineDivider()

        // Inline flat filter actions directly on the canvas
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RepoFilterChip(
                text = labelFilter ?: "Label",
                active = !labelFilter.isNullOrBlank(),
                onClick = { showLabelSheet = true },
            )

            RepoFilterChip(
                text = authorFilter?.let { "@$it" } ?: "Author",
                active = !authorFilter.isNullOrBlank(),
                leadingIcon = LitHubIcons.Person,
                onClick = { showAuthorDialog = true },
            )

            Box {
                RepoFilterChip(
                    text = sortOption.label,
                    active = sortOption != RepoIssueSort.UPDATED,
                    leadingIcon = LitHubIcons.Sort,
                    onClick = { showSortMenu = true },
                )
                LitHubDropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false },
                ) {
                    RepoIssueSort.entries.forEach { option ->
                        LitHubDropdownMenuItem(
                            text = option.label,
                            trailingIcon = if (option == sortOption) {
                                {
                                    Icon(
                                        imageVector = LitHubIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                showSortMenu = false
                                onSortOptionChange(option)
                            },
                        )
                    }
                }
            }

            if (hasActiveFilters) {
                Row(
                    modifier = Modifier
                        .clickable(onClick = onClearFilters)
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = null,
                        tint = extended.coral,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = extended.coral,
                        maxLines = 1,
                    )
                }
            }
        }

        LitHubHairlineDivider()
    }

    if (showLabelSheet) {
        val labelSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        LitHubModalBottomSheet(
            onDismissRequest = { showLabelSheet = false },
            sheetState = labelSheetState,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        ) {
            RepoLabelFilterPickerContent(
                selectedLabel = labelFilter,
                availableLabels = availableLabels,
                isLoading = isLoadingLabels,
                onSelectLabel = { chosen ->
                    showLabelSheet = false
                    onLabelFilterChange(chosen)
                },
                onDismiss = { showLabelSheet = false },
            )
        }
    }

    if (showAuthorDialog) {
        RepoAuthorFilterDialog(
            initialAuthor = authorFilter.orEmpty(),
            onConfirm = { author ->
                showAuthorDialog = false
                onAuthorFilterChange(author)
            },
            onClear = {
                showAuthorDialog = false
                onAuthorFilterChange(null)
            },
            onDismiss = { showAuthorDialog = false },
        )
    }
}

@Composable
private fun RepoFilterChip(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
) {
    val contentColor = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .background(
                if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RepoStateTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }
        }
        LitHubHairlineDivider()
    }
}

@Composable
private fun RepoLabelFilterPickerContent(
    selectedLabel: String?,
    availableLabels: List<RepoLabel>,
    isLoading: Boolean,
    onSelectLabel: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var customInput by remember(selectedLabel) { mutableStateOf(selectedLabel.orEmpty()) }
    val filteredLabels = remember(availableLabels, customInput) {
        val q = customInput.trim()
        if (q.isEmpty()) availableLabels
        else availableLabels.filter { it.name.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Filter by label",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!selectedLabel.isNullOrBlank()) {
                TextButton(onClick = { onSelectLabel(null) }) {
                    Text("Clear")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LitHubOutlinedTextField(
                value = customInput,
                onValueChange = { customInput = it },
                placeholder = { Text("Type or pick a label") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        onSelectLabel(customInput.trim().takeIf { it.isNotEmpty() })
                    },
                ),
            )
            FilledTonalButton(
                onClick = { onSelectLabel(customInput.trim().takeIf { it.isNotEmpty() }) },
                shape = LitHubControlShape,
            ) {
                Text("Apply")
            }
        }

        when {
            isLoading && availableLabels.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            filteredLabels.isNotEmpty() -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                ) {
                    items(
                        items = filteredLabels,
                        key = { it.name },
                        contentType = { "filter_label_option" },
                    ) { label ->
                        val isSelected = label.name.equals(selectedLabel, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectLabel(label.name) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LitHubLabelChip(
                                name = label.name,
                                colorHex = label.colorHex,
                            )
                            if (label.description.isNotBlank()) {
                                Text(
                                    text = label.description,
                                    style = LitHubMetaTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                Text(
                    text = if (availableLabels.isEmpty()) "Enter any label name above and tap Apply." else "No matching repository labels.",
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun RepoAuthorFilterDialog(
    initialAuthor: String,
    onConfirm: (String?) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var authorInput by remember(initialAuthor) { mutableStateOf(initialAuthor) }
    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filter by author") },
        text = {
            LitHubOutlinedTextField(
                value = authorInput,
                onValueChange = { authorInput = it },
                placeholder = { Text("GitHub username (e.g. octocat)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        onConfirm(authorInput.trim().removePrefix("@").takeIf { it.isNotEmpty() })
                    },
                ),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(authorInput.trim().removePrefix("@").takeIf { it.isNotEmpty() })
                },
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (initialAuthor.isNotBlank()) {
                    TextButton(onClick = onClear) {
                        Text("Clear")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoIssuesScreen(
    owner: String,
    repoName: String,
    state: RepoIssuesSheetState,
    onSelectFilter: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onSearchSubmit: () -> Unit = {},
    onLabelFilterChange: (String?) -> Unit = {},
    onAuthorFilterChange: (String?) -> Unit = {},
    onSortOptionChange: (RepoIssueSort) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onRetry: () -> Unit,
    onLoadMore: () -> Unit = {},
    onOpenIssue: (Int) -> Unit,
    onOpenComposer: () -> Unit,
    onDismissComposer: () -> Unit,
    onCreateIssue: (title: String, body: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var isFilterExpanded by remember { mutableStateOf(true) }
    val labelColors = remember(state.availableLabels) {
        state.availableLabels.associate { it.name to it.colorHex }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = "Issues",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$owner/$repoName",
                                    style = LitHubMetaTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { isFilterExpanded = !isFilterExpanded }) {
                                Box {
                                    Icon(
                                        imageVector = LitHubIcons.Search,
                                        contentDescription = if (isFilterExpanded) "Hide filters" else "Show filters",
                                        tint = if (state.hasActiveFilters) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    if (state.hasActiveFilters) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                            }
                            TextButton(
                                onClick = onOpenComposer,
                                modifier = Modifier.padding(end = 6.dp),
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "New",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                    )
                    LitHubHairlineDivider()
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                RepoStateTabs(
                    options = listOf("Open", "Closed"),
                    selectedIndex = if (state.filterState.equals("closed", ignoreCase = true)) 1 else 0,
                    onSelect = { idx -> onSelectFilter(if (idx == 0) "open" else "closed") },
                )
                AnimatedVisibility(
                    visible = isFilterExpanded,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    RepoListFilterBar(
                        searchQuery = state.searchQuery,
                        searchPlaceholder = "Filter issues by keyword…",
                        labelFilter = state.labelFilter,
                        authorFilter = state.authorFilter,
                        sortOption = state.sortOption,
                        availableLabels = state.availableLabels,
                        isLoadingLabels = state.isLoadingLabels,
                        hasActiveFilters = state.hasActiveFilters,
                        onSearchQueryChange = onSearchQueryChange,
                        onSearchSubmit = onSearchSubmit,
                        onLabelFilterChange = onLabelFilterChange,
                        onAuthorFilterChange = onAuthorFilterChange,
                        onSortOptionChange = onSortOptionChange,
                        onClearFilters = onClearFilters,
                    )
                }

                when {
                    state.isLoading -> LitHubListSkeleton(itemCount = 7)
                    state.errorMessage != null -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LitHubErrorState(
                            message = state.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                    state.issues.isEmpty() -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 32.dp)
                            .padding(bottom = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.IssueOpened,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(30.dp),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (state.hasActiveFilters) "No matching issues" else "No ${state.filterState} issues",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = if (state.hasActiveFilters) {
                                    "Try adjusting or clearing your active filters."
                                } else {
                                    "Issues for $owner/$repoName will appear here."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            if (state.hasActiveFilters) {
                                TextButton(onClick = onClearFilters) {
                                    Text(
                                        text = "Clear filters",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else if (state.filterState == "open") {
                                TextButton(onClick = onOpenComposer) {
                                    Icon(
                                        imageVector = LitHubIcons.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "New Issue",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        val issuesListState = rememberLazyListState()
                        LaunchedEffect(
                            issuesListState,
                            state.issues.size,
                            state.hasMore,
                            state.isLoading,
                            state.isLoadingMore,
                        ) {
                            if (!state.hasMore || state.isLoading || state.isLoadingMore || state.issues.isEmpty()) {
                                return@LaunchedEffect
                            }
                            snapshotFlow {
                                val lastVisible = issuesListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                                lastVisible >= (state.issues.size - 4).coerceAtLeast(0)
                            }
                                .distinctUntilChanged()
                                .collect { nearBottom ->
                                    if (nearBottom) {
                                        onLoadMore()
                                    }
                                }
                        }
                        LazyColumn(
                            state = issuesListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                        ) {
                            itemsIndexed(
                                items = state.issues,
                                key = { _, issue -> issue.number },
                                contentType = { _, _ -> "repo_issue" },
                            ) { index, issue ->
                                RepoIssueRow(
                                    issue = issue,
                                    labelColors = labelColors,
                                    onClick = { onOpenIssue(issue.number) },
                                )
                                if (index < state.issues.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                }
                            }
                            if (state.isLoadingMore) {
                                item(key = "issues_loading_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Text(
                                                text = "Loading more…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.isComposerOpen) {
            LitHubPredictiveBackContainer(
                enabled = true,
                onBack = { if (!state.isCreatingIssue) onDismissComposer() },
                modifier = Modifier.fillMaxSize(),
            ) {
                NewIssueComposerContent(
                    repoFullName = "$owner/$repoName",
                    isSubmitting = state.isCreatingIssue,
                    onCancel = onDismissComposer,
                    onSubmit = onCreateIssue,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepoIssueRow(
    issue: IssueSummary,
    labelColors: Map<String, String> = emptyMap(),
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isClosed = issue.state.equals("closed", ignoreCase = true)
    val normalizedReason = issue.stateReason?.lowercase()
    val isMutedClose = isClosed && (normalizedReason == "not_planned" || normalizedReason == "duplicate")
    val statusColor = when {
        !isClosed -> extended.emerald
        isMutedClose -> extended.textTertiary
        else -> extended.purple
    }
    val statusBg = when {
        !isClosed -> extended.emeraldContainer
        isMutedClose -> extended.surfaceInset
        else -> extended.purpleContainer
    }
    val statusLabel = when {
        !isClosed -> "Open"
        normalizedReason == "not_planned" -> "Not planned"
        normalizedReason == "duplicate" -> "Duplicate"
        normalizedReason == "completed" -> "Completed"
        else -> "Closed"
    }
    val statusIcon = when {
        !isClosed -> LitHubIcons.IssueOpened
        isMutedClose -> LitHubIcons.Close
        else -> LitHubIcons.CheckCircleOutline
    }
    val statusDescription = when {
        !isClosed -> "Open"
        normalizedReason == "not_planned" -> "Closed as not planned"
        normalizedReason == "duplicate" -> "Closed as duplicate"
        normalizedReason == "completed" -> "Closed as completed"
        else -> "Closed"
    }
    val relativeTime = remember(issue.updatedAt) { formatRelativeTime(issue.updatedAt) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = statusDescription,
                tint = statusColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(16.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = issue.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (relativeTime.isNotBlank()) {
                Text(
                    text = relativeTime,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = extended.textTertiary,
                    maxLines = 1,
                )
            }
        }

        if (issue.labels.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(start = 26.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                issue.labels.take(4).forEach { label ->
                    LitHubLabelChip(
                        name = label,
                        colorHex = labelColors[label],
                    )
                }
                if (issue.labels.size > 4) {
                    RepoMicroTag(
                        label = "+${issue.labels.size - 4}",
                        containerColor = extended.surfaceInset,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RepoMicroTag(
                label = statusLabel,
                containerColor = statusBg,
                contentColor = statusColor,
            )
            LitHubAvatar(
                avatarUrl = issue.authorAvatarUrl.ifBlank { null },
                fallbackName = issue.author,
                size = 18.dp,
            )
            val metaText = remember(issue.number, issue.author) {
                listOf("#${issue.number}", issue.author).filter { it.isNotBlank() }.joinToString(" · ")
            }
            Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (issue.commentsCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.ChatBubbleOutline,
                        contentDescription = null,
                        tint = extended.textTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = formatCompactCount(issue.commentsCount),
                        style = LitHubNumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        color = extended.textTertiary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewIssueComposerContent(
    repoFullName: String,
    isSubmitting: Boolean,
    onCancel: () -> Unit,
    onSubmit: (title: String, body: String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var title by remember { mutableStateOf("") }
    var bodyValue by remember { mutableStateOf(TextFieldValue("")) }
    val bodyFocusRequester = remember { FocusRequester() }
    val bodyScrollState = rememberScrollState()
    val canSubmit = title.isNotBlank() && !isSubmitting

    val insertMarkdown: (String, Int) -> Unit = { snippet, cursorOffset ->
        val text = bodyValue.text
        val start = bodyValue.selection.start.coerceIn(0, text.length)
        val end = bodyValue.selection.end.coerceIn(start, text.length)
        val updated = text.substring(0, start) + snippet + text.substring(end)
        val nextCursor = (start + cursorOffset).coerceIn(0, updated.length)
        bodyValue = TextFieldValue(
            text = updated,
            selection = TextRange(nextCursor),
        )
        bodyFocusRequester.requestFocus()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LitHubTopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = { if (!isSubmitting) onCancel() },
                            enabled = !isSubmitting,
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "New Issue",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = repoFullName,
                                style = LitHubMonoMetaTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { onSubmit(title.trim(), bodyValue.text) },
                            enabled = canSubmit,
                            modifier = Modifier.padding(end = 6.dp),
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Text(
                                    text = "Create",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = if (canSubmit) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        extended.textTertiary
                                    },
                                )
                            }
                        }
                    },
                )
                LitHubHairlineDivider()
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Full-width borderless Title input directly on the canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                if (title.isEmpty()) {
                    Text(
                        text = "Issue title",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = extended.textTertiary,
                    )
                }
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    enabled = !isSubmitting,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { bodyFocusRequester.requestFocus() },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

            // Full-height borderless Markdown body canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(bodyScrollState)
                    .clickable(enabled = !isSubmitting) {
                        bodyFocusRequester.requestFocus()
                    }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                if (bodyValue.text.isEmpty()) {
                    Text(
                        text = "Describe the issue, steps to reproduce, or add Markdown…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = extended.textTertiary,
                    )
                }
                BasicTextField(
                    value = bodyValue,
                    onValueChange = { bodyValue = it },
                    enabled = !isSubmitting,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 240.dp)
                        .focusRequester(bodyFocusRequester),
                )
            }

            // Docked flat Markdown helper bar above keyboard / navigation bar
            LitHubHairlineDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extended.codeWell)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val shortcuts = listOf(
                        "H" to ("## " to 3),
                        "B" to ("****" to 2),
                        "`" to ("``" to 1),
                        "Task" to ("- [ ] " to 6),
                        "Code" to ("```\n\n```" to 4),
                    )
                    shortcuts.forEach { (label, insertion) ->
                        val (snippet, offset) = insertion
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clickable(enabled = !isSubmitting) {
                                    insertMarkdown(snippet, offset)
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                        )
                    }
                }
                Text(
                    text = "Markdown",
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textTertiary,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
    }
}

// --- 4. Repo Pull Requests Sheet ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoPullRequestsScreen(
    owner: String,
    repoName: String,
    defaultBranch: String,
    activeBranch: String,
    state: RepoPullRequestsSheetState,
    onSelectFilter: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onSearchSubmit: () -> Unit = {},
    onLabelFilterChange: (String?) -> Unit = {},
    onAuthorFilterChange: (String?) -> Unit = {},
    onSortOptionChange: (RepoIssueSort) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onRetry: () -> Unit,
    onLoadMore: () -> Unit = {},
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    onOpenComposer: () -> Unit,
    onDismissComposer: () -> Unit,
    onRetryBranches: () -> Unit,
    onCreatePullRequest: (title: String, body: String, head: String, base: String, draft: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var isFilterExpanded by remember { mutableStateOf(true) }
    val labelColors = remember(state.availableLabels) {
        state.availableLabels.associate { it.name to it.colorHex }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LitHubTopAppBar(
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Pull Requests",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$owner/$repoName",
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { isFilterExpanded = !isFilterExpanded }) {
                        Box {
                            Icon(
                                imageVector = LitHubIcons.Search,
                                contentDescription = if (isFilterExpanded) "Hide filters" else "Show filters",
                                tint = if (state.hasActiveFilters || isFilterExpanded) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            if (state.hasActiveFilters) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                            }
                        }
                    }
                    FilledTonalButton(
                        onClick = onOpenComposer,
                        shape = LitHubControlShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "New PR",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            RepoSegmentedControl(
                options = listOf("Open", "Closed"),
                selectedIndex = if (state.filterState.equals("closed", ignoreCase = true)) 1 else 0,
                onSelect = { idx -> onSelectFilter(if (idx == 0) "open" else "closed") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            AnimatedVisibility(
                visible = isFilterExpanded,
                enter = LitHubMotion.expandEnter(),
                exit = LitHubMotion.collapseExit(),
            ) {
                RepoListFilterBar(
                    searchQuery = state.searchQuery,
                    searchPlaceholder = "Filter pull requests by keyword...",
                    labelFilter = state.labelFilter,
                    authorFilter = state.authorFilter,
                    sortOption = state.sortOption,
                    availableLabels = state.availableLabels,
                    isLoadingLabels = state.isLoadingLabels,
                    hasActiveFilters = state.hasActiveFilters,
                    onSearchQueryChange = onSearchQueryChange,
                    onSearchSubmit = onSearchSubmit,
                    onLabelFilterChange = onLabelFilterChange,
                    onAuthorFilterChange = onAuthorFilterChange,
                    onSortOptionChange = onSortOptionChange,
                    onClearFilters = onClearFilters,
                )
            }

            when {
                state.isLoading -> LitHubListSkeleton(itemCount = 7)
                state.errorMessage != null -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubErrorState(
                        message = state.errorMessage,
                        onRetry = onRetry,
                    )
                }
                state.pullRequests.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    if (state.hasActiveFilters) {
                        LitHubEmptyState(
                            title = "No matching pull requests",
                            subtitle = "Try adjusting or clearing your active filters.",
                            icon = LitHubIcons.GitPullRequest,
                            actionLabel = "Clear filters",
                            onAction = onClearFilters,
                        )
                    } else {
                        LitHubEmptyState(
                            title = "No ${state.filterState} pull requests",
                            subtitle = "Pull requests for $owner/$repoName will appear here.",
                            icon = LitHubIcons.GitPullRequest,
                            actionLabel = if (state.filterState == "open") "New PR" else null,
                            onAction = if (state.filterState == "open") onOpenComposer else null,
                        )
                    }
                }
                else -> {
                    val prsListState = rememberLazyListState()
                    LaunchedEffect(
                        prsListState,
                        state.pullRequests.size,
                        state.hasMore,
                        state.isLoading,
                        state.isLoadingMore,
                    ) {
                        if (!state.hasMore || state.isLoading || state.isLoadingMore || state.pullRequests.isEmpty()) {
                            return@LaunchedEffect
                        }
                        snapshotFlow {
                            val lastVisible = prsListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                            lastVisible >= (state.pullRequests.size - 4).coerceAtLeast(0)
                        }
                            .distinctUntilChanged()
                            .collect { nearBottom ->
                                if (nearBottom) {
                                    onLoadMore()
                                }
                            }
                    }
                    LazyColumn(
                        state = prsListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        itemsIndexed(
                            items = state.pullRequests,
                            key = { _, pr -> pr.number },
                            contentType = { _, _ -> "repo_pr" },
                        ) { index, pr ->
                            RepoPullRequestRow(
                                pr = pr,
                                commentCount = state.commentCounts[pr.number] ?: 0,
                                labelColors = labelColors,
                                onClick = {
                                    val targetRepo = pr.repoFullName.ifBlank { "$owner/$repoName" }
                                    onOpenPr(targetRepo, pr.number)
                                },
                            )
                            if (index < state.pullRequests.lastIndex) {
                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                            }
                        }
                        if (state.isLoadingMore) {
                            item(key = "prs_loading_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Text(
                                            text = "Loading more…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.isComposerOpen) {
        LitHubPredictiveBackContainer(
            enabled = true,
            onBack = { if (!state.isCreatingPr) onDismissComposer() },
        ) {
            CreatePullRequestSheetContent(
                repoFullName = "$owner/$repoName",
                defaultBranch = defaultBranch.ifBlank { "main" },
                activeBranch = activeBranch,
                branches = state.branches,
                isLoadingBranches = state.isLoadingBranches,
                branchesError = state.branchesError,
                isSubmitting = state.isCreatingPr,
                onRetryBranches = onRetryBranches,
                onCancel = onDismissComposer,
                onSubmit = onCreatePullRequest,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePullRequestSheetContent(
    repoFullName: String,
    defaultBranch: String,
    activeBranch: String,
    branches: List<RepoBranchItem>,
    isLoadingBranches: Boolean,
    branchesError: String?,
    isSubmitting: Boolean,
    onRetryBranches: () -> Unit,
    onCancel: () -> Unit,
    onSubmit: (title: String, body: String, head: String, base: String, draft: Boolean) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val branchNames = remember(branches, defaultBranch, activeBranch) {
        buildList {
            branches.forEach { add(it.name) }
            if (defaultBranch.isNotBlank() && none { it == defaultBranch }) add(defaultBranch)
            if (activeBranch.isNotBlank() && none { it == activeBranch }) add(activeBranch)
        }.distinct()
    }

    var baseBranch by remember(defaultBranch) { mutableStateOf(defaultBranch) }
    var headBranch by remember {
        mutableStateOf(
            branchNames.firstOrNull { it != defaultBranch }
                ?: activeBranch.takeIf { it.isNotBlank() && it != defaultBranch }
                ?: "",
        )
    }
    var hasUserPickedHead by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var isDraft by remember { mutableStateOf(false) }

    LaunchedEffect(branchNames, baseBranch) {
        if (!hasUserPickedHead && (headBranch.isBlank() || headBranch == baseBranch)) {
            val candidate = branchNames.firstOrNull { it != baseBranch }
            if (candidate != null) {
                headBranch = candidate
            }
        }
    }

    val sameBranchError = headBranch.isNotBlank() && baseBranch.isNotBlank() && headBranch == baseBranch
    val canSubmit = title.isNotBlank() &&
        headBranch.isNotBlank() &&
        baseBranch.isNotBlank() &&
        !sameBranchError &&
        !isSubmitting

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LitHubTopAppBar(
                    modifier = Modifier.statusBarsPadding(),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    navigationIcon = {
                        IconButton(
                            onClick = { if (!isSubmitting) onCancel() },
                            enabled = !isSubmitting,
                        ) {
                            Icon(
                                imageVector = LitHubIcons.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "New Pull Request",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = repoFullName,
                                style = LitHubMonoMetaTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Branch pickers: Base <- Head
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlatBranchPickerField(
                        label = "Base",
                        selectedBranch = baseBranch,
                        branches = branchNames,
                        isLoading = isLoadingBranches,
                        enabled = !isSubmitting,
                        onSelect = { baseBranch = it },
                        modifier = Modifier.weight(1f),
                    )
                    FlatBranchPickerField(
                        label = "Compare (head)",
                        selectedBranch = headBranch.ifBlank { "Select branch" },
                        branches = branchNames,
                        isLoading = isLoadingBranches,
                        enabled = !isSubmitting,
                        onSelect = {
                            hasUserPickedHead = true
                            headBranch = it
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                if (branchesError != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = branchesError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRetryBranches, enabled = !isSubmitting) {
                            Text("Retry")
                        }
                    }
                } else if (sameBranchError) {
                    Text(
                        text = "Head and base branches must be different.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (!isLoadingBranches && branchNames.size <= 1) {
                    Text(
                        text = "Only one branch found. Push another branch to open a pull request.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textTertiary,
                    )
                }
            }

            LitHubOutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                placeholder = { Text("Concise summary of the pull request") },
                singleLine = true,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            )

            LitHubOutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Description (Markdown)") },
                placeholder = { Text("Explain what changed and why...") },
                minLines = 5,
                maxLines = 14,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isSubmitting) { isDraft = !isDraft }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Create as draft",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Cannot be merged until marked ready for review.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = isDraft,
                    onCheckedChange = { isDraft = it },
                    enabled = !isSubmitting,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onSubmit(title, body, headBranch, baseBranch, isDraft) },
                    enabled = canSubmit,
                    shape = LitHubControlShape,
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(if (isDraft) "Create Draft PR" else "Create Pull Request")
                }
            }
        }
    }
}

@Composable
internal fun FlatBranchPickerField(
    label: String,
    selectedBranch: String,
    branches: List<String>,
    isLoading: Boolean,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(LitHubControlShape)
                .border(
                    width = 1.dp,
                    color = extended.cardBorder,
                    shape = LitHubControlShape,
                )
                .clickable(enabled = enabled && branches.isNotEmpty()) { expanded = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.AccountTree,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = selectedBranch,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isLoading && branches.isEmpty()) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 1.5.dp,
                    )
                } else {
                    Icon(
                        imageVector = LitHubIcons.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        LitHubDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            branches.forEach { branchName ->
                LitHubDropdownMenuItem(
                    text = branchName,
                    trailingIcon = if (branchName == selectedBranch) {
                        {
                            Icon(
                                imageVector = LitHubIcons.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelect(branchName)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepoPullRequestRow(
    pr: PullRequestDetail,
    commentCount: Int = 0,
    labelColors: Map<String, String> = emptyMap(),
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isDraft = pr.isDraft || pr.state == PrState.DRAFT
    val (statusLabel, statusBg, statusFg) = when (pr.state) {
        PrState.OPEN -> Triple("Open", extended.emeraldContainer, extended.emerald)
        PrState.DRAFT -> Triple("Draft", extended.surfaceInset, MaterialTheme.colorScheme.onSurfaceVariant)
        PrState.MERGED -> Triple("Merged", extended.purpleContainer, extended.purple)
        PrState.CLOSED -> Triple("Closed", extended.coralContainer, extended.coral)
    }
    val relativeTime = remember(pr.createdAtRelative) { formatRelativeTime(pr.createdAtRelative) }
    val effectiveComments = maxOf(commentCount, pr.comments.size)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LitHubAvatar(
            avatarUrl = pr.authorAvatarUrl.ifBlank { null },
            fallbackName = pr.authorLogin,
            size = 28.dp,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = pr.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (relativeTime.isNotBlank()) {
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }
            if (pr.labels.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pr.labels.take(4).forEach { label ->
                        LitHubLabelChip(
                            name = label,
                            colorHex = labelColors[label],
                        )
                    }
                    if (pr.labels.size > 4) {
                        RepoMicroTag(
                            label = "+${pr.labels.size - 4}",
                            containerColor = extended.surfaceInset,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RepoMicroTag(
                    label = statusLabel,
                    containerColor = statusBg,
                    contentColor = statusFg,
                )
                if (isDraft && pr.state != PrState.DRAFT) {
                    RepoMicroTag(
                        label = "Draft",
                        containerColor = extended.surfaceInset,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val metaText = remember(pr.number, pr.authorLogin) {
                    listOf("#${pr.number}", pr.authorLogin).filter { it.isNotBlank() }.joinToString(" · ")
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (pr.additions > 0 || pr.deletions > 0) {
                    Text(
                        text = "+${pr.additions}",
                        style = LitHubMonoMetaTextStyle,
                        color = extended.emerald,
                    )
                    Text(
                        text = "-${pr.deletions}",
                        style = LitHubMonoMetaTextStyle,
                        color = extended.coral,
                    )
                }
                if (effectiveComments > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.ChatBubbleOutline,
                            contentDescription = null,
                            tint = extended.textTertiary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = formatCompactCount(effectiveComments),
                            style = LitHubNumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            color = extended.textTertiary,
                        )
                    }
                }
            }
        }
    }
}


// --- 7. Releases Screen ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoReleasesScreen(
    owner: String,
    repoName: String,
    branch: String,
    state: RepoReleasesSheetState,
    canManageReleases: Boolean = false,
    downloadsByUrlFlow: StateFlow<ImmutableMap<String, DownloadTask>>,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit = {},
    onDownloadAsset: (ReleaseAsset) -> Unit,
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onRetryDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onSelectRelease: (ReleaseItem) -> Unit = {},
    onDismissReleaseDetail: () -> Unit = {},
    onOpenCreateRelease: () -> Unit = {},
    onOpenEditRelease: (ReleaseItem) -> Unit = {},
    onDismissReleaseComposer: () -> Unit = {},
    onGenerateReleaseNotes: (tagName: String, onGenerated: (String) -> Unit) -> Unit = { _, _ -> },
    onSaveRelease: (editing: ReleaseItem?, tagName: String, name: String, body: String, draft: Boolean, prerelease: Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteRelease: (ReleaseItem) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val downloadsByUrl by downloadsByUrlFlow.collectAsStateWithLifecycle()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    val baseRawImageUrl = remember(owner, repoName, branch) {
        val ref = branch.ifBlank { "HEAD" }
        "https://raw.githubusercontent.com/$owner/$repoName/$ref/"
    }
    val baseWebUrl = remember(owner, repoName, branch) {
        val ref = branch.ifBlank { "HEAD" }
        "https://github.com/$owner/$repoName/blob/$ref/"
    }
    val latestReleaseId = remember(state.releases) {
        state.releases.firstOrNull { !it.isPrerelease && !it.isDraft }?.id
    }

    LaunchedEffect(
        listState,
        state.releases.size,
        state.hasMore,
        state.isLoading,
        state.isLoadingMore,
        state.loadMoreError,
    ) {
        if (
            !state.hasMore ||
            state.isLoading ||
            state.isLoadingMore ||
            state.loadMoreError != null ||
            state.releases.isEmpty()
        ) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= (state.releases.size - 3).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collect { nearBottom ->
                if (nearBottom) {
                    onLoadMore()
                }
            }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LitHubTopAppBar(
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Releases",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$owner/$repoName",
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    if (canManageReleases) {
                        FilledTonalButton(
                            onClick = onOpenCreateRelease,
                            shape = LitHubControlShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.padding(end = 12.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "New release",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                state.isLoading && state.releases.isEmpty() -> LitHubListSkeleton(itemCount = 6)
                state.errorMessage != null && state.releases.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubErrorState(
                        message = state.errorMessage,
                        onRetry = onRetry,
                    )
                }
                state.releases.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubEmptyState(
                        title = "No releases yet",
                        subtitle = "Published releases and downloadable assets will appear here.",
                        icon = LitHubIcons.LocalOffer,
                    )
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        itemsIndexed(
                            items = state.releases,
                            key = { _, it -> it.id },
                            contentType = { _, _ -> "repo_release" },
                        ) { index, release ->
                            ReleaseCard(
                                release = release,
                                isLatest = release.id == latestReleaseId,
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                                downloadsByUrl = downloadsByUrl,
                                onDownloadAsset = onDownloadAsset,
                                onPauseDownload = onPauseDownload,
                                onResumeDownload = onResumeDownload,
                                onRetryDownload = onRetryDownload,
                                onCancelDownload = onCancelDownload,
                                onOpenUrl = onOpenUrl,
                                onUserClick = onUserClick,
                                onClick = { onSelectRelease(release) },
                            )
                            if (index < state.releases.lastIndex) {
                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                            }
                        }
                        if (state.isLoadingMore || state.loadMoreError != null) {
                            item(key = "releases-pagination-footer", contentType = "pagination-footer") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (state.isLoadingMore) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = "Loading more…",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    } else if (state.loadMoreError != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = state.loadMoreError,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.error,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            TextButton(
                                                onClick = onLoadMore,
                                                shape = LitHubControlShape,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Text(
                                                    text = "Retry",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val selectedRelease = state.selectedRelease
    if (selectedRelease != null) {
        ReleaseDetailSheet(
            release = selectedRelease,
            isLatest = selectedRelease.id == latestReleaseId,
            canManageReleases = canManageReleases,
            isDeleting = state.isDeletingRelease,
            baseRawImageUrl = baseRawImageUrl,
            baseWebUrl = baseWebUrl,
            downloadsByUrl = downloadsByUrl,
            onDownloadAsset = onDownloadAsset,
            onPauseDownload = onPauseDownload,
            onResumeDownload = onResumeDownload,
            onRetryDownload = onRetryDownload,
            onCancelDownload = onCancelDownload,
            onOpenUrl = onOpenUrl,
            onUserClick = onUserClick,
            onEdit = { onOpenEditRelease(selectedRelease) },
            onDelete = { onDeleteRelease(selectedRelease) },
            onDismiss = onDismissReleaseDetail,
        )
    }

    if (state.isComposerOpen) {
        ReleaseComposerSheet(
            editingRelease = state.editingRelease,
            isSaving = state.isSavingRelease,
            isGeneratingNotes = state.isGeneratingNotes,
            onGenerateNotes = onGenerateReleaseNotes,
            onSave = { tagName, name, body, draft, prerelease ->
                onSaveRelease(state.editingRelease, tagName, name, body, draft, prerelease)
            },
            onDismiss = onDismissReleaseComposer,
        )
    }
}

@Composable
private fun ReleaseCard(
    release: ReleaseItem,
    isLatest: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    downloadsByUrl: Map<String, DownloadTask> = emptyMap(),
    onDownloadAsset: (ReleaseAsset) -> Unit,
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onRetryDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val extended = LitHubTheme.extendedColors
    val publishedRelative = remember(release.publishedAt) { formatRelativeTime(release.publishedAt) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RepoMicroTag(
                        label = release.tagName,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f, fill = false),
                        leadingIcon = {
                            Icon(
                                imageVector = LitHubIcons.LocalOffer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp),
                            )
                        },
                    )
                    if (isLatest) {
                        RepoMicroTag(
                            label = "Latest",
                            containerColor = extended.emeraldContainer,
                            contentColor = extended.emerald,
                        )
                    } else if (release.isPrerelease) {
                        RepoMicroTag(
                            label = "Pre-release",
                            containerColor = extended.amberContainer,
                            contentColor = extended.amber,
                        )
                    } else if (release.isDraft) {
                        RepoMicroTag(
                            label = "Draft",
                            containerColor = extended.surfaceInset,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (release.htmlUrl.isNotBlank()) {
                    val externalUrlOpener = LocalExternalUrlOpener.current
                    IconButton(
                        onClick = { externalUrlOpener?.invoke(release.htmlUrl) ?: onOpenUrl(release.htmlUrl) },
                    ) {
                        Icon(
                            imageVector = LitHubIcons.OpenInNew,
                            contentDescription = "Open release in browser",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (release.name.isNotBlank() && release.name != release.tagName) {
                Text(
                    text = release.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            val metaLine = listOf(release.authorLogin, publishedRelative)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (release.body.isNotBlank()) {
                val (previewMarkdown, isTruncated) = remember(release.body) {
                    val lines = release.body.lines()
                    val exceedsLines = lines.size > 12
                    val exceedsChars = release.body.length > 600
                    if (!exceedsLines && !exceedsChars) {
                        release.body to false
                    } else {
                        val lineCapped = if (exceedsLines) lines.take(12).joinToString("\n") else release.body
                        val charCapped = if (lineCapped.length > 600) {
                            lineCapped.take(600).substringBeforeLast('\n', missingDelimiterValue = lineCapped.take(600))
                        } else {
                            lineCapped
                        }
                        charCapped.trimEnd() + "\n…" to true
                    }
                }
                LitHubMarkdown(
                    markdown = previewMarkdown,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                    onLinkClick = onOpenUrl,
                    onUserClick = onUserClick,
                )
                if (isTruncated) {
                    Text(
                        text = "Tap to read full release notes",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (release.assets.isNotEmpty()) {
                Text(
                    text = "ASSETS (${release.assets.size})",
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(LitHubControlShape)
                        .background(extended.surfaceInset),
                ) {
                    release.assets.forEachIndexed { index, asset ->
                        ReleaseAssetRow(
                            asset = asset,
                            downloadTask = downloadsByUrl[asset.downloadUrl],
                            onDownloadAsset = onDownloadAsset,
                            onPauseDownload = onPauseDownload,
                            onResumeDownload = onResumeDownload,
                            onRetryDownload = onRetryDownload,
                            onCancelDownload = onCancelDownload,
                            onOpenUrl = onOpenUrl,
                        )
                    }
                }
            }
    }
}

@Composable
private fun ReleaseAssetRow(
    asset: ReleaseAsset,
    downloadTask: DownloadTask?,
    onDownloadAsset: (ReleaseAsset) -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onRetryDownload: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val context = LocalContext.current
    val extended = LitHubTheme.extendedColors
    val imagePreviewer = LocalImagePreviewer.current
    val isPreviewableImage = remember(asset.name, asset.downloadUrl) {
        asset.downloadUrl.isNotBlank() && isImageFilePath(asset.name)
    }
    val activeTask = downloadTask?.takeIf { it.status != DownloadStatus.CANCELLED }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = asset.downloadUrl.isNotBlank()) {
                when (activeTask?.status) {
                    DownloadStatus.RUNNING, DownloadStatus.QUEUED -> onPauseDownload(activeTask.id)
                    DownloadStatus.PAUSED -> onResumeDownload(activeTask.id)
                    DownloadStatus.FAILED -> onRetryDownload(activeTask.id)
                    else -> onDownloadAsset(asset)
                }
            }
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = when (activeTask?.status) {
                    DownloadStatus.COMPLETED -> LitHubIcons.CheckCircle
                    DownloadStatus.PAUSED -> LitHubIcons.Pause
                    else -> LitHubIcons.Download
                },
                contentDescription = "Download ${asset.name}",
                tint = when (activeTask?.status) {
                    DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                    DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(16.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = asset.name,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = when (activeTask?.status) {
                    DownloadStatus.QUEUED -> "Preparing download…"
                    DownloadStatus.RUNNING -> {
                        val downloaded = Formatter.formatShortFileSize(context, activeTask.downloadedBytes.coerceAtLeast(0L))
                        val total = activeTask.totalBytes.takeIf { it > 0L }?.let { Formatter.formatShortFileSize(context, it) }
                        val sizePart = if (total != null) "$downloaded / $total" else downloaded
                        listOfNotNull(
                            if (!activeTask.isIndeterminate) "${activeTask.progressPercent}%" else null,
                            sizePart,
                            activeTask.speedBytesPerSec.takeIf { it > 0L }?.let { "${Formatter.formatShortFileSize(context, it)}/s" },
                            activeTask.threadCount.takeIf { it > 1 }?.let { "${it}T" },
                        ).joinToString(" · ")
                    }
                    DownloadStatus.PAUSED -> {
                        val downloaded = Formatter.formatShortFileSize(context, activeTask.downloadedBytes.coerceAtLeast(0L))
                        val total = activeTask.totalBytes.takeIf { it > 0L }?.let { Formatter.formatShortFileSize(context, it) }
                        val sizePart = if (total != null) "$downloaded / $total" else downloaded
                        "Paused · ${activeTask.progressPercent}% · $sizePart"
                    }
                    DownloadStatus.FAILED -> {
                        "Failed · ${activeTask.errorMessage ?: "Tap to retry"}"
                    }
                    DownloadStatus.COMPLETED -> {
                        val size = activeTask.totalBytes.takeIf { it > 0L }
                            ?.let { Formatter.formatShortFileSize(context, it) }
                            ?: asset.sizeBytes.takeIf { it > 0L }?.let { Formatter.formatShortFileSize(context, it) }
                        listOfNotNull("Downloaded", size).joinToString(" · ")
                    }
                    else -> listOfNotNull(
                        asset.sizeBytes.takeIf { it > 0L }?.let { Formatter.formatShortFileSize(context, it) },
                        "${formatCompactCount(asset.downloadCount)} downloads",
                    ).joinToString(" · ")
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = if (activeTask?.status == DownloadStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        extended.textTertiary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when (activeTask?.status) {
                DownloadStatus.QUEUED, DownloadStatus.RUNNING -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
                    ) {
                        LitHubIconButton(
                            onClick = { onPauseDownload(activeTask.id) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Pause,
                                contentDescription = "Pause ${asset.name}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        LitHubIconButton(
                            onClick = { onCancelDownload(activeTask.id) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = "Cancel ${asset.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                DownloadStatus.PAUSED -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
                    ) {
                        LitHubIconButton(
                            onClick = { onResumeDownload(activeTask.id) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.PlayCircle,
                                contentDescription = "Resume ${asset.name}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        LitHubIconButton(
                            onClick = { onCancelDownload(activeTask.id) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = "Cancel ${asset.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                DownloadStatus.FAILED -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
                    ) {
                        LitHubIconButton(
                            onClick = { onRetryDownload(activeTask.id) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.PlayCircle,
                                contentDescription = "Retry ${asset.name}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        LitHubIconButton(
                            onClick = { onCancelDownload(activeTask.id) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = "Cancel ${asset.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                else -> {
                    if (isPreviewableImage && imagePreviewer != null) {
                        Surface(
                            onClick = {
                                imagePreviewer(
                                    MediaPreviewRequest(
                                        imageUrl = asset.downloadUrl,
                                        title = asset.name,
                                        sourceUrl = asset.downloadUrl,
                                    ),
                                )
                            },
                            shape = RoundedCornerShape(0.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "Preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (asset.downloadUrl.isNotBlank()) {
                        LitHubIconButton(
                            onClick = { onOpenUrl(asset.downloadUrl) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.OpenInNew,
                                contentDescription = "Open ${asset.name} in browser",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
        if (activeTask != null &&
            (activeTask.status == DownloadStatus.QUEUED ||
                activeTask.status == DownloadStatus.RUNNING ||
                activeTask.status == DownloadStatus.PAUSED)
        ) {
            if (activeTask.isIndeterminate && activeTask.status != DownloadStatus.PAUSED) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 26.dp, end = 8.dp),
                )
            } else {
                LinearProgressIndicator(
                    progress = { (activeTask.progressPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 26.dp, end = 8.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReleaseDetailSheet(
    release: ReleaseItem,
    isLatest: Boolean,
    canManageReleases: Boolean,
    isDeleting: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    downloadsByUrl: Map<String, DownloadTask> = emptyMap(),
    onDownloadAsset: (ReleaseAsset) -> Unit,
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onRetryDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val publishedRelative = remember(release.publishedAt) { formatRelativeTime(release.publishedAt) }
    val releaseTitle = release.name.ifBlank { release.tagName }
    val releaseMarkdownBlocks = rememberParsedMarkdown(
        markdown = release.body,
        baseRawImageUrl = baseRawImageUrl,
        baseWebUrl = baseWebUrl,
    )
    val releaseDetailsState = rememberMarkdownDetailsState(release.id, release.tagName)
    var confirmDelete by remember { mutableStateOf(false) }

    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = { if (!isDeleting) onDismiss() },
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(
                                onClick = { if (!isDeleting) onDismiss() },
                                enabled = !isDeleting,
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = releaseTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (release.name.isNotBlank() && release.tagName.isNotBlank() && release.name != release.tagName) {
                                    Text(
                                        text = release.tagName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        actions = {
                            if (canManageReleases) {
                                IconButton(
                                    onClick = onEdit,
                                    enabled = !isDeleting,
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.Edit,
                                        contentDescription = "Edit release",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { confirmDelete = true },
                                    enabled = !isDeleting,
                                ) {
                                    if (isDeleting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = LitHubIcons.DeleteOutline,
                                            contentDescription = "Delete release",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                            if (release.htmlUrl.isNotBlank()) {
                                val externalUrlOpener = LocalExternalUrlOpener.current
                                IconButton(
                                    onClick = { externalUrlOpener?.invoke(release.htmlUrl) ?: onOpenUrl(release.htmlUrl) },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.OpenInNew,
                                        contentDescription = "Open release in browser",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        },
                    )
                }
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            ) {
                item(key = "release_detail_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            RepoMicroTag(
                                label = release.tagName,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f, fill = false),
                                leadingIcon = {
                                    Icon(
                                        imageVector = LitHubIcons.LocalOffer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                },
                            )
                            if (isLatest) {
                                RepoMicroTag(
                                    label = "Latest",
                                    containerColor = extended.emeraldContainer,
                                    contentColor = extended.emerald,
                                )
                            } else if (release.isPrerelease) {
                                RepoMicroTag(
                                    label = "Pre-release",
                                    containerColor = extended.amberContainer,
                                    contentColor = extended.amber,
                                )
                            } else if (release.isDraft) {
                                RepoMicroTag(
                                    label = "Draft",
                                    containerColor = extended.surfaceInset,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        val metaLine = listOf(release.authorLogin, publishedRelative)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (release.body.isNotBlank()) {
                    litHubMarkdownItems(
                        blocks = releaseMarkdownBlocks,
                        keyPrefix = "release_md_${release.id}",
                        onLinkClick = onOpenUrl,
                        onUserClick = onUserClick,
                        baseRawImageUrl = baseRawImageUrl,
                        baseWebUrl = baseWebUrl,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        detailsState = releaseDetailsState,
                    )
                } else {
                    item(key = "release_detail_no_notes") {
                        Text(
                            text = "No release notes provided.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }

                if (release.assets.isNotEmpty()) {
                    item(key = "release_detail_assets_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "ASSETS (${release.assets.size})",
                                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    itemsIndexed(
                        items = release.assets,
                        key = { index, asset -> "release_asset_${index}_${asset.downloadUrl.ifBlank { asset.name }}" },
                        contentType = { _, _ -> "release_asset" },
                    ) { index, asset ->
                        val isFirst = index == 0
                        val isLast = index == release.assets.lastIndex
                        val topRadius = if (isFirst) 10.dp else 0.dp
                        val bottomRadius = if (isLast) 10.dp else 0.dp
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = if (isFirst) 12.dp else 0.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = topRadius,
                                        topEnd = topRadius,
                                        bottomStart = bottomRadius,
                                        bottomEnd = bottomRadius,
                                    ),
                                )
                                .background(extended.surfaceInset),
                        ) {
                            ReleaseAssetRow(
                                asset = asset,
                                downloadTask = downloadsByUrl[asset.downloadUrl],
                                onDownloadAsset = onDownloadAsset,
                                onPauseDownload = onPauseDownload,
                                onResumeDownload = onResumeDownload,
                                onRetryDownload = onRetryDownload,
                                onCancelDownload = onCancelDownload,
                                onOpenUrl = onOpenUrl,
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        LitHubAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete release?") },
            text = { Text("Delete release \"${release.name.ifBlank { release.tagName }}\"? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReleaseComposerSheet(
    editingRelease: ReleaseItem?,
    isSaving: Boolean,
    isGeneratingNotes: Boolean,
    onGenerateNotes: (tagName: String, onGenerated: (String) -> Unit) -> Unit,
    onSave: (tagName: String, name: String, body: String, draft: Boolean, prerelease: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var tagName by remember(editingRelease) { mutableStateOf(editingRelease?.tagName.orEmpty()) }
    var releaseName by remember(editingRelease) { mutableStateOf(editingRelease?.name.orEmpty()) }
    var releaseBody by remember(editingRelease) { mutableStateOf(editingRelease?.body.orEmpty()) }
    var isDraft by remember(editingRelease) { mutableStateOf(editingRelease?.isDraft ?: false) }
    var isPrerelease by remember(editingRelease) { mutableStateOf(editingRelease?.isPrerelease ?: false) }
    val isEditing = editingRelease != null

    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = { if (!isSaving) onDismiss() },
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(
                                onClick = { if (!isSaving) onDismiss() },
                                enabled = !isSaving,
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Text(
                                text = if (isEditing) "Edit release" else "New release",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LitHubOutlinedTextField(
                    value = tagName,
                    onValueChange = { tagName = it },
                    label = { Text("Tag name") },
                    placeholder = { Text("v1.0.0") },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )

                LitHubOutlinedTextField(
                    value = releaseName,
                    onValueChange = { releaseName = it },
                    label = { Text("Release title") },
                    placeholder = { Text("Optional title (defaults to tag)") },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "RELEASE NOTES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = {
                            onGenerateNotes(tagName.trim()) { generated ->
                                releaseBody = if (releaseBody.isBlank()) {
                                    generated
                                } else {
                                    "${releaseBody.trimEnd()}\n\n$generated"
                                }
                            }
                        },
                        enabled = tagName.isNotBlank() && !isSaving && !isGeneratingNotes,
                    ) {
                        if (isGeneratingNotes) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        } else {
                            Icon(
                                imageVector = LitHubIcons.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text("Auto-generate notes")
                    }
                }

                LitHubOutlinedTextField(
                    value = releaseBody,
                    onValueChange = { releaseBody = it },
                    placeholder = { Text("Describe changes in this release (Markdown supported)") },
                    minLines = 5,
                    maxLines = 14,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Save as draft",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = isDraft,
                        onCheckedChange = { isDraft = it },
                        enabled = !isSaving,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Mark as pre-release",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = isPrerelease,
                        onCheckedChange = { isPrerelease = it },
                        enabled = !isSaving,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = {
                            onSave(
                                tagName.trim(),
                                releaseName.trim(),
                                releaseBody.trim(),
                                isDraft,
                                isPrerelease,
                            )
                        },
                        enabled = tagName.isNotBlank() && !isSaving,
                        shape = LitHubControlShape,
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(if (isEditing) "Save changes" else if (isDraft) "Save draft" else "Publish release")
                    }
                }
            }
        }
    }
}

// --- 8. Contributors & Stargazers People Sheet ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoPeopleScreen(
    repoFullName: String,
    state: RepoPeopleSheetState,
    onSelectTab: (Int) -> Unit,
    onRetry: () -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LitHubTopAppBar(
                title = "People",
                subtitle = repoFullName,
                onBack = onDismiss,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            RepoSegmentedControl(
                options = listOf("Contributors", "Stargazers"),
                selectedIndex = state.selectedTab,
                onSelect = onSelectTab,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            val isLoading = if (state.selectedTab == 0) state.isLoadingContributors else state.isLoadingStargazers
            val users = if (state.selectedTab == 0) state.contributors else state.stargazers

            when {
                isLoading && users.isEmpty() -> LitHubListSkeleton(itemCount = 7)
                state.errorMessage != null && users.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubErrorState(
                        message = state.errorMessage,
                        onRetry = onRetry,
                    )
                }
                users.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubEmptyState(
                        title = if (state.selectedTab == 0) "No contributors found" else "No stargazers yet",
                        subtitle = if (state.selectedTab == 0) {
                            "Contributor stats are not available for this repository."
                        } else {
                            "Be the first to star this repository."
                        },
                        icon = LitHubIcons.Group,
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        if (state.selectedTab == 0 && state.contributorStats.isNotEmpty()) {
                            itemsIndexed(
                                items = state.contributorStats,
                                key = { _, contributor -> "contrib_${contributor.login}" },
                                contentType = { _, _ -> "repo_contributor" },
                            ) { index, contributor ->
                                RepoContributorRow(
                                    contributor = contributor,
                                    onClick = { onUserClick(contributor.login) },
                                )
                                if (index < state.contributorStats.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = users,
                                key = { _, user -> "${state.selectedTab}_${user.login}" },
                                contentType = { _, _ -> "repo_user" },
                            ) { index, user ->
                                RepoUserRow(
                                    user = user,
                                    onClick = { onUserClick(user.login) },
                                )
                                if (index < users.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoUserRow(
    user: UserSummary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LitHubAvatar(
            avatarUrl = user.avatarUrl,
            fallbackName = user.login,
            size = 36.dp,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = user.login,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOf(user.name, user.bio)
                .firstOrNull { it.isNotBlank() && !it.equals(user.login, ignoreCase = true) }
                ?: user.type.takeIf { it.isNotBlank() && !it.equals("User", ignoreCase = true) }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = LitHubTheme.extendedColors.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun RepoContributorRow(
    contributor: RepoContributor,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LitHubAvatar(
            avatarUrl = contributor.avatarUrl,
            fallbackName = contributor.login,
            size = 36.dp,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = contributor.login,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (contributor.contributions > 0) {
                Text(
                    text = "${formatCompactCount(contributor.contributions)} ${if (contributor.contributions == 1) "commit" else "commits"}",
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        if (contributor.contributions > 0) {
            RepoMicroTag(
                label = formatCompactCount(contributor.contributions),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
            )
        }
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = LitHubTheme.extendedColors.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun RepoForksScreen(
    repoFullName: String,
    state: RepoForksSheetState,
    onSelectSort: (RepoForksSort) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit = {},
    onRepoClick: (owner: String, name: String) -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val sortOptions = remember { RepoForksSort.entries }
    val sortLabels = remember { sortOptions.map { it.label } }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LitHubTopAppBar(
                title = "Forks",
                subtitle = repoFullName,
                onBack = onDismiss,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            RepoSegmentedControl(
                options = sortLabels,
                selectedIndex = sortOptions.indexOf(state.selectedSort).coerceAtLeast(0),
                onSelect = { index -> onSelectSort(sortOptions[index]) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            when {
                state.isLoading && state.forks.isEmpty() -> LitHubListSkeleton(itemCount = 7)
                state.errorMessage != null && state.forks.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubErrorState(
                        message = state.errorMessage,
                        onRetry = onRetry,
                    )
                }
                state.forks.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubEmptyState(
                        title = "No forks yet",
                        subtitle = "Forks of this repository will appear here.",
                        icon = LitHubIcons.CallSplit,
                    )
                }
                else -> {
                    val forksListState = rememberLazyListState()
                    LaunchedEffect(
                        forksListState,
                        state.forks.size,
                        state.hasMore,
                        state.isLoading,
                        state.isLoadingMore,
                    ) {
                        if (!state.hasMore || state.isLoading || state.isLoadingMore || state.forks.isEmpty()) {
                            return@LaunchedEffect
                        }
                        snapshotFlow {
                            val lastVisible = forksListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                            lastVisible >= (state.forks.size - 4).coerceAtLeast(0)
                        }
                            .distinctUntilChanged()
                            .collect { nearBottom ->
                                if (nearBottom) {
                                    onLoadMore()
                                }
                            }
                    }
                    LazyColumn(
                        state = forksListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        itemsIndexed(
                            items = state.forks,
                            key = { _, fork -> "fork_${fork.fullName.lowercase()}" },
                            contentType = { _, _ -> "repo_fork" },
                        ) { index, fork ->
                            LitHubRepoRow(
                                owner = fork.owner,
                                name = fork.name,
                                ownerAvatarUrl = fork.ownerAvatarUrl,
                                description = fork.description,
                                language = fork.primaryLanguage,
                                starsCount = fork.starsCount,
                                forksCount = fork.forksCount,
                                updatedAt = fork.updatedAtRelative,
                                onClick = { onRepoClick(fork.owner, fork.name) },
                                onOwnerClick = { onUserClick(fork.owner) },
                            )
                            if (index < state.forks.lastIndex) {
                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                            }
                        }
                        if (state.isLoadingMore) {
                            item(key = "forks_loading_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Text(
                                            text = "Loading more…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

