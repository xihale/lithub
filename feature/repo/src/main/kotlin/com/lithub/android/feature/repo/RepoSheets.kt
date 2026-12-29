package com.lithub.android.feature.repo
import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.ComposerTriggerToken
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubComposerScaffold
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFullScreenSheetScaffold
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubLabelChip
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubMarkdownComposer
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.LitHubTouchTargetClusterSpacing
import com.lithub.android.core.designsystem.component.LocalImagePreviewer
import com.lithub.android.core.designsystem.component.MediaPreviewRequest
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.isImageFilePath
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.litHubMinTouchTarget
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberMarkdownAnchorNavigator
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
import com.lithub.android.core.designsystem.component.shareTextUrl
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubNumericTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.DownloadStatus
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestTemplate
import com.lithub.android.core.model.ReleaseAsset
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContributor
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.UserStarList
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.lithub.android.core.designsystem.R as DesignSystemR

private val EmptyWorkItemSearchQueryFlow: StateFlow<String> = MutableStateFlow("")

@Composable
internal fun RepoMicroTag(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .clip(LitHubControlShape)
                .background(containerColor)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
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
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var showCreateForm by remember { mutableStateOf(false) }
    var newListName by remember { mutableStateOf("") }
    var newListDescription by remember { mutableStateOf("") }
    var newListPrivate by remember { mutableStateOf(false) }
    var listToDelete by remember { mutableStateOf<UserStarList?>(null) }
    var wasDeletingPendingList by remember { mutableStateOf(false) }
    val canDismissSheet = !state.isSaving && !state.isCreatingList && state.deletingListId == null
    val extended = LitHubTheme.extendedColors

    LaunchedEffect(listToDelete, state.deletingListId) {
        val pending = listToDelete
        when {
            pending == null -> wasDeletingPendingList = false
            state.deletingListId == pending.id -> wasDeletingPendingList = true
            wasDeletingPendingList && state.deletingListId == null -> {
                listToDelete = null
                wasDeletingPendingList = false
            }
        }
    }

    LitHubModalBottomSheet(
        onDismissRequest = { if (canDismissSheet) onDismiss() },
        sheetState = sheetState,
        dismissEnabled = canDismissSheet,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(bottom = 20.dp),
        ) {
            Row(
                modifier =
                    Modifier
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
                        text = stringResource(R.string.repo_star_lists_title),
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
                    Text(
                        stringResource(
                            if (showCreateForm) R.string.repo_action_cancel else R.string.repo_star_lists_new_list,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.size(8.dp))

            if (showCreateForm) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LitHubOutlinedTextField(
                        value = newListName,
                        onValueChange = { newListName = it },
                        label = { Text(stringResource(R.string.repo_star_lists_name_label)) },
                        placeholder = { Text(stringResource(R.string.repo_star_lists_name_placeholder)) },
                        singleLine = true,
                        enabled = !state.isCreatingList,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LitHubOutlinedTextField(
                        value = newListDescription,
                        onValueChange = { newListDescription = it },
                        label = { Text(stringResource(R.string.repo_star_lists_description_label)) },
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
                                text = stringResource(R.string.repo_star_lists_private_title),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.repo_star_lists_private_subtitle),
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
                            Text(stringResource(R.string.repo_star_lists_create))
                        }
                    }
                }
            }

            if (state.errorMessage != null) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = state.errorMessage.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.errorCanRetry) {
                        TextButton(onClick = if (state.errorFromSave) onSave else onRetry) {
                            Text(stringResource(R.string.repo_action_retry))
                        }
                    }
                }
            }

            when {
                state.isLoading && state.lists.isEmpty() -> {
                    Row(
                        modifier =
                            Modifier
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
                            text = stringResource(R.string.repo_star_lists_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                state.lists.isEmpty() -> {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.repo_star_lists_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.repo_star_lists_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier =
                            Modifier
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
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = onUnstar,
                    enabled = !state.isSaving,
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                ) {
                    Icon(
                        imageVector = LitHubIcons.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.repo_star_lists_remove_star))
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
                    Text(
                        stringResource(
                            if (state.hasListChanges) R.string.repo_settings_action_save else R.string.repo_action_done,
                        ),
                    )
                }
            }
        }
    }

    val pendingDelete = listToDelete
    if (pendingDelete != null) {
        val isDeletingList = state.deletingListId == pendingDelete.id
        LitHubDestructiveConfirmDialog(
            title = stringResource(R.string.repo_star_lists_delete_title),
            message = stringResource(R.string.repo_star_lists_delete_message, pendingDelete.name),
            confirmLabel = stringResource(R.string.repo_action_delete),
            dismissLabel = stringResource(R.string.repo_action_cancel),
            isLoading = isDeletingList,
            onConfirm = { onDeleteList(pendingDelete.id) },
            onDismiss = {
                if (!isDeletingList) {
                    listToDelete = null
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
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (isSelected) LitHubIcons.CheckCircle else LitHubIcons.RadioButtonUnchecked,
            contentDescription =
                if (isSelected) {
                    stringResource(DesignSystemR.string.designsystem_triage_selected_cd)
                } else {
                    stringResource(R.string.repo_not_selected_cd)
                },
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
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (list.isPrivate) {
                    RepoMicroTag(
                        label = stringResource(R.string.repo_badge_private),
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
                    contentDescription = stringResource(R.string.repo_star_lists_delete_cd, list.name),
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
                text = stringResource(R.string.repo_fork_sheet_title, repoName),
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
                        text = stringResource(R.string.repo_fork_sheet_heading),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (hasForked) {
                        RepoMicroTag(
                            label = stringResource(R.string.repo_fork_badge_forked),
                            containerColor = extended.emerald.copy(alpha = 0.14f),
                            contentColor = extended.emerald,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.repo_fork_sheet_description, repoFullName),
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
                Text(
                    stringResource(
                        if (isForking) R.string.repo_fork_action_forking else R.string.repo_action_fork,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isForking,
            ) {
                Text(stringResource(R.string.repo_action_cancel))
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
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.repo_watch_sheet_title),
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
                title = stringResource(R.string.repo_watch_participating_title),
                subtitle = stringResource(R.string.repo_watch_participating_subtitle),
                isSelected = currentState == RepoWatchState.NOT_WATCHING,
                onClick = { onSelectState(RepoWatchState.NOT_WATCHING) },
            )
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
            WatchOptionRow(
                icon = LitHubIcons.Visibility,
                title = stringResource(R.string.repo_watch_all_title),
                subtitle = stringResource(R.string.repo_watch_all_subtitle),
                isSelected = currentState == RepoWatchState.WATCHING,
                onClick = { onSelectState(RepoWatchState.WATCHING) },
            )
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
            WatchOptionRow(
                icon = LitHubIcons.VisibilityOff,
                title = stringResource(R.string.repo_watch_ignore_title),
                subtitle = stringResource(R.string.repo_watch_ignore_subtitle),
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
        modifier =
            Modifier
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
                style =
                    MaterialTheme.typography.titleMedium.copy(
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
                contentDescription = stringResource(DesignSystemR.string.designsystem_triage_selected_cd),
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
    onCompareRefs: (() -> Unit)? = null,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var showCreateBranchForm by remember { mutableStateOf(false) }
    var newBranchName by remember { mutableStateOf("") }
    var branchToDelete by remember { mutableStateOf<String?>(null) }
    var wasDeletingPendingBranch by remember { mutableStateOf(false) }

    LaunchedEffect(branchToDelete, state.deletingBranchName) {
        val pending = branchToDelete
        when {
            pending == null -> wasDeletingPendingBranch = false
            state.deletingBranchName == pending -> wasDeletingPendingBranch = true
            wasDeletingPendingBranch && state.deletingBranchName == null -> {
                branchToDelete = null
                wasDeletingPendingBranch = false
            }
        }
    }

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.repo_switch_branch_or_tag),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (onCompareRefs != null) {
                        TextButton(
                            onClick = onCompareRefs,
                            enabled = !state.isMutatingBranch,
                        ) {
                            Icon(
                                imageVector = LitHubIcons.CompareArrows,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.repo_compare_title))
                        }
                    }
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
                            Text(
                                stringResource(
                                    if (showCreateBranchForm) {
                                        R.string.repo_action_cancel
                                    } else {
                                        R.string.repo_branch_new_branch
                                    },
                                ),
                            )
                        }
                    }
                }
            }

            if (showCreateBranchForm && canManageBranches && state.selectedTab == 0) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LitHubOutlinedTextField(
                        value = newBranchName,
                        onValueChange = { newBranchName = it },
                        label = { Text(stringResource(R.string.repo_branch_new_name_label)) },
                        placeholder = { Text(stringResource(R.string.repo_branch_new_name_placeholder)) },
                        supportingText = {
                            Text(stringResource(R.string.repo_branch_from_supporting, activeBranch))
                        },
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
                            Text(stringResource(R.string.repo_branch_create))
                        }
                    }
                }
            }

            LitHubSegmentedControl(
                options =
                    listOf(
                        if (state.branches.isNotEmpty()) {
                            stringResource(R.string.repo_branch_tab_branches_count, state.branches.size)
                        } else {
                            stringResource(R.string.repo_branch_tab_branches)
                        },
                        if (state.tags.isNotEmpty()) {
                            stringResource(R.string.repo_branch_tab_tags_count, state.tags.size)
                        } else {
                            stringResource(R.string.repo_branch_tab_tags)
                        },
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
                            error = state.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                }

                items.isEmpty() -> {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        LitHubEmptyState(
                            title =
                                stringResource(
                                    if (state.selectedTab == 0) {
                                        R.string.repo_branch_empty_branches_title
                                    } else {
                                        R.string.repo_branch_empty_tags_title
                                    },
                                ),
                            subtitle =
                                stringResource(
                                    if (state.selectedTab == 0) {
                                        R.string.repo_branch_empty_branches_subtitle
                                    } else {
                                        R.string.repo_branch_empty_tags_subtitle
                                    },
                                ),
                            icon = if (state.selectedTab == 0) LitHubIcons.AccountTree else LitHubIcons.LocalOffer,
                        )
                    }
                }

                else -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LazyColumn(
                            modifier =
                                Modifier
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
                                    canDelete =
                                        canManageBranches &&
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
        val isDeletingBranch = state.deletingBranchName == pendingDeleteBranch
        LitHubDestructiveConfirmDialog(
            title = stringResource(R.string.repo_branch_delete_title),
            message = stringResource(R.string.repo_branch_delete_message, pendingDeleteBranch),
            confirmLabel = stringResource(R.string.repo_action_delete),
            dismissLabel = stringResource(R.string.repo_action_cancel),
            isLoading = isDeletingBranch,
            onConfirm = { onDeleteBranch(pendingDeleteBranch) },
            onDismiss = {
                if (!isDeletingBranch) {
                    branchToDelete = null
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
        modifier =
            Modifier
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
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isDefault) {
                    RepoMicroTag(
                        label = stringResource(R.string.repo_branch_badge_default),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                } else if (item.isProtected) {
                    RepoMicroTag(
                        label = stringResource(R.string.repo_branch_badge_protected),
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
                contentDescription = stringResource(DesignSystemR.string.designsystem_triage_selected_cd),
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
                        contentDescription = stringResource(R.string.repo_branch_delete_cd, item.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

// --- 3. Repo Issues Sheet + New Issue Composer ---

@Composable
internal fun RepoIssuesScreen(
    owner: String,
    repoName: String,
    state: RepoIssuesSheetState,
    searchQueryFlow: StateFlow<String> = EmptyWorkItemSearchQueryFlow,
    canTriageIssues: Boolean = false,
    onSelectFilter: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onSearchSubmit: () -> Unit = {},
    onLabelFilterChange: (String?) -> Unit = {},
    onAuthorFilterChange: (String?) -> Unit = {},
    onSortOptionChange: (RepoIssueSort) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit = {},
    onOpenIssue: (Int) -> Unit,
    onOpenComposer: () -> Unit,
    onDismissComposer: () -> Unit,
    onLoadTriageOptions: (IssueComposerTriageKind, Boolean) -> Unit = { _, _ -> },
    onRetryTemplates: () -> Unit = {},
    onOpenExternalUrl: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit = onOpenExternalUrl,
    onUserClick: (String) -> Unit = {},
    onCreateIssue: (
        title: String,
        body: String,
        labels: List<String>,
        assignees: List<String>,
        milestone: Int?,
    ) -> Unit,
    onDismiss: () -> Unit,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    composerSuggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingComposerSuggestions: Boolean = false,
    onComposerTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
) {
    val labelColors =
        remember(state.availableLabels) {
            state.availableLabels.associate { it.name to it.colorHex }
        }
    val hasSearchQuery = rememberHasSearchQuery(searchQueryFlow)
    val showPinnedStrip =
        state.pinnedIssues.isNotEmpty() &&
            shouldShowPinnedIssues(
                filterState = state.filterState,
                searchQuery = if (hasSearchQuery) "query" else "",
                labelFilter = state.labelFilter,
                authorFilter = state.authorFilter,
            )

    RepoWorkItemListScaffold(
        title = stringResource(R.string.repo_settings_issues),
        subtitle = "$owner/$repoName",
        filterState = state.filterState,
        searchQueryFlow = searchQueryFlow,
        searchPlaceholder = stringResource(R.string.repo_issues_search_placeholder),
        labelFilter = state.labelFilter,
        authorFilter = state.authorFilter,
        sortOption = state.sortOption,
        availableLabels = state.availableLabels,
        isLoadingLabels = state.isLoadingLabels,
        hasActiveFilters = state.hasActiveFilters,
        items = state.issues,
        isLoading = state.isLoading,
        isRefreshing = state.isRefreshing,
        errorMessage = state.errorMessage,
        hasMore = state.hasMore,
        isLoadingMore = state.isLoadingMore,
        loadMoreError = state.loadMoreError,
        isComposerOpen = state.isComposerOpen,
        onSelectFilter = onSelectFilter,
        onSearchQueryChange = onSearchQueryChange,
        onSearchSubmit = onSearchSubmit,
        onLabelFilterChange = onLabelFilterChange,
        onAuthorFilterChange = onAuthorFilterChange,
        onSortOptionChange = onSortOptionChange,
        onClearFilters = onClearFilters,
        onRetry = onRetry,
        onRefresh = onRefresh,
        onLoadMore = onLoadMore,
        onDismiss = onDismiss,
        itemKey = { it.number },
        itemContentType = { "repo_issue" },
        showTopBarDivider = true,
        tintFilterIconWhenExpanded = false,
        centerErrorState = true,
        initialFiltersExpanded = state.initialFiltersExpanded,
        loadingMoreKey = "issues_loading_more",
        headerContent =
            if (showPinnedStrip) {
                {
                    RepoPinnedIssuesStrip(
                        pinnedIssues = state.pinnedIssues,
                        onOpenIssue = onOpenIssue,
                    )
                }
            } else {
                null
            },
        primaryAction = {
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
                    text = stringResource(R.string.repo_action_new),
                    style =
                        MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        emptyContent = {
            val hasActiveFilters = state.hasActiveFilters || rememberHasSearchQuery(searchQueryFlow)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
            ) {
                if (hasActiveFilters) {
                    LitHubEmptyState(
                        title = stringResource(R.string.repo_issues_empty_matching),
                        subtitle = stringResource(R.string.repo_filters_adjust_subtitle),
                        icon = LitHubIcons.IssueOpened,
                        actionLabel = stringResource(R.string.repo_actions_clear_filters),
                        onAction = onClearFilters,
                    )
                } else {
                    LitHubEmptyState(
                        title =
                            stringResource(
                                when (state.filterState) {
                                    "open" -> R.string.repo_issues_empty_open
                                    "closed" -> R.string.repo_issues_empty_closed
                                    else -> R.string.repo_issues_empty_all
                                },
                            ),
                        subtitle = stringResource(R.string.repo_issues_empty_subtitle, "$owner/$repoName"),
                        icon = LitHubIcons.IssueOpened,
                        actionLabel =
                            if (state.filterState == "open") stringResource(R.string.repo_issues_new_issue) else null,
                        onAction = if (state.filterState == "open") onOpenComposer else null,
                    )
                }
            }
        },
        composerContent = {
            NewIssueComposerFlow(
                repoFullName = "$owner/$repoName",
                state = state,
                canTriageIssues = canTriageIssues,
                onLoadTriageOptions = onLoadTriageOptions,
                onRetryTemplates = onRetryTemplates,
                onOpenExternalUrl = onOpenExternalUrl,
                onOpenUrl = onOpenUrl,
                onUserClick = onUserClick,
                onCancel = onDismissComposer,
                onSubmit = onCreateIssue,
                savedReplies = savedReplies,
                onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
                composerSuggestions = composerSuggestions,
                isLoadingComposerSuggestions = isLoadingComposerSuggestions,
                onComposerTriggerChanged = onComposerTriggerChanged,
            )
        },
        itemContent = { issue ->
            RepoIssueRow(
                issue = issue,
                labelColors = labelColors,
                onClick = { onOpenIssue(issue.number) },
            )
        },
    )
}

@Composable
internal fun RepoPinnedIssuesStrip(
    pinnedIssues: ImmutableList<IssueSummary>,
    onOpenIssue: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.PushPin,
                contentDescription = stringResource(R.string.repo_issues_pinned_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.repo_issues_pinned_header),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pinnedIssues.take(MAX_PINNED_ISSUES).forEach { issue ->
                RepoPinnedIssueCard(
                    issue = issue,
                    onClick = { onOpenIssue(issue.number) },
                )
            }
        }
        LitHubHairlineDivider()
    }
}

@Composable
private fun RepoPinnedIssueCard(
    issue: IssueSummary,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isClosed = issue.state.equals("closed", ignoreCase = true)
    val statusColor = if (isClosed) extended.purple else extended.emerald
    val statusIcon = if (isClosed) LitHubIcons.CheckCircleOutline else LitHubIcons.IssueOpened

    Surface(
        onClick = onClick,
        shape = LitHubCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, extended.hairline),
        modifier =
            Modifier
                .fillMaxWidth()
                .litHubMinTouchTarget(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.padding(top = 2.dp).size(16.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = issue.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                RepoPinnedIssueMetaRow(issue = issue)
            }
        }
    }
}

@Composable
private fun RepoPinnedIssueMetaRow(issue: IssueSummary) {
    val tertiary = LitHubTheme.extendedColors.textTertiary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "#${issue.number}",
            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
            color = tertiary,
        )
        if (issue.commentsCount > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.ChatBubbleOutline,
                    contentDescription = null,
                    tint = tertiary,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = issue.commentsCount.toString(),
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = tertiary,
                )
            }
        }
    }
}

private const val MAX_PINNED_ISSUES = 3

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
    val statusColor =
        when {
            !isClosed -> extended.emerald
            isMutedClose -> extended.textTertiary
            else -> extended.purple
        }
    val statusBg =
        when {
            !isClosed -> extended.emeraldContainer
            isMutedClose -> extended.surfaceInset
            else -> extended.purpleContainer
        }
    val statusLabel =
        stringResource(
            when {
                !isClosed -> R.string.repo_issue_status_open
                normalizedReason == "not_planned" -> R.string.repo_issue_status_not_planned
                normalizedReason == "duplicate" -> R.string.repo_issue_status_duplicate
                normalizedReason == "completed" -> R.string.repo_issue_status_completed
                else -> R.string.repo_issue_status_closed
            },
        )
    val statusIcon =
        when {
            !isClosed -> LitHubIcons.IssueOpened
            isMutedClose -> LitHubIcons.Close
            else -> LitHubIcons.CheckCircleOutline
        }
    val statusDescription =
        stringResource(
            when {
                !isClosed -> R.string.repo_issue_status_open
                normalizedReason == "not_planned" -> R.string.repo_issue_status_cd_not_planned
                normalizedReason == "duplicate" -> R.string.repo_issue_status_cd_duplicate
                normalizedReason == "completed" -> R.string.repo_issue_status_cd_completed
                else -> R.string.repo_issue_status_closed
            },
        )
    val relativeTime = rememberFormattedRelativeTime(issue.updatedAt)

    Column(
        modifier =
            Modifier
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
                modifier =
                    Modifier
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
            modifier =
                Modifier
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
            val metaText =
                remember(issue.number, issue.author) {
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

// --- 4. Repo Pull Requests Sheet ---

@Composable
internal fun RepoPullRequestsScreen(
    owner: String,
    repoName: String,
    defaultBranch: String,
    activeBranch: String,
    state: RepoPullRequestsSheetState,
    searchQueryFlow: StateFlow<String> = EmptyWorkItemSearchQueryFlow,
    onSelectFilter: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onSearchSubmit: () -> Unit = {},
    onLabelFilterChange: (String?) -> Unit = {},
    onAuthorFilterChange: (String?) -> Unit = {},
    onSortOptionChange: (RepoIssueSort) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit = {},
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    onOpenComposer: () -> Unit,
    onDismissComposer: () -> Unit,
    onRetryBranches: () -> Unit,
    onCompareBranches: ((base: String, head: String) -> Unit)? = null,
    onBaseBranchChange: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    onUserClick: (String) -> Unit = {},
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    composerSuggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingComposerSuggestions: Boolean = false,
    onComposerTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    onCreatePullRequest: (title: String, body: String, head: String, base: String, draft: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val labelColors =
        remember(state.availableLabels) {
            state.availableLabels.associate { it.name to it.colorHex }
        }

    RepoWorkItemListScaffold(
        title = stringResource(R.string.repo_settings_section_pull_requests),
        subtitle = "$owner/$repoName",
        filterState = state.filterState,
        searchQueryFlow = searchQueryFlow,
        searchPlaceholder = stringResource(R.string.repo_prs_search_placeholder),
        labelFilter = state.labelFilter,
        authorFilter = state.authorFilter,
        sortOption = state.sortOption,
        availableLabels = state.availableLabels,
        isLoadingLabels = state.isLoadingLabels,
        hasActiveFilters = state.hasActiveFilters,
        items = state.pullRequests,
        isLoading = state.isLoading,
        isRefreshing = state.isRefreshing,
        errorMessage = state.errorMessage,
        hasMore = state.hasMore,
        isLoadingMore = state.isLoadingMore,
        loadMoreError = state.loadMoreError,
        isComposerOpen = state.isComposerOpen,
        onSelectFilter = onSelectFilter,
        onSearchQueryChange = onSearchQueryChange,
        onSearchSubmit = onSearchSubmit,
        onLabelFilterChange = onLabelFilterChange,
        onAuthorFilterChange = onAuthorFilterChange,
        onSortOptionChange = onSortOptionChange,
        onClearFilters = onClearFilters,
        onRetry = onRetry,
        onRefresh = onRefresh,
        onLoadMore = onLoadMore,
        onDismiss = onDismiss,
        itemKey = { it.number },
        itemContentType = { "repo_pr" },
        showTopBarDivider = false,
        tintFilterIconWhenExpanded = true,
        centerErrorState = false,
        initialFiltersExpanded = state.initialFiltersExpanded,
        loadingMoreKey = "prs_loading_more",
        primaryAction = {
            FilledTonalButton(
                onClick = onOpenComposer,
                shape = LitHubControlShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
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
                    text = stringResource(R.string.repo_prs_new_pr),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
        emptyContent = {
            val hasActiveFilters = state.hasActiveFilters || rememberHasSearchQuery(searchQueryFlow)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
            ) {
                if (hasActiveFilters) {
                    LitHubEmptyState(
                        title = stringResource(R.string.repo_prs_empty_matching),
                        subtitle = stringResource(R.string.repo_filters_adjust_subtitle),
                        icon = LitHubIcons.GitPullRequest,
                        actionLabel = stringResource(R.string.repo_actions_clear_filters),
                        onAction = onClearFilters,
                    )
                } else {
                    LitHubEmptyState(
                        title =
                            stringResource(
                                when (state.filterState) {
                                    "open" -> R.string.repo_prs_empty_open
                                    "closed" -> R.string.repo_prs_empty_closed
                                    else -> R.string.repo_prs_empty_all
                                },
                            ),
                        subtitle = stringResource(R.string.repo_prs_empty_subtitle, "$owner/$repoName"),
                        icon = LitHubIcons.GitPullRequest,
                        actionLabel =
                            if (state.filterState == "open") stringResource(R.string.repo_prs_new_pr) else null,
                        onAction = if (state.filterState == "open") onOpenComposer else null,
                    )
                }
            }
        },
        composerContent = {
            CreatePullRequestSheetContent(
                repoFullName = "$owner/$repoName",
                defaultBranch = defaultBranch.ifBlank { "main" },
                activeBranch = activeBranch,
                initialBaseBranch = state.initialBaseBranch,
                initialHeadBranch = state.initialHeadBranch,
                branches = state.branches,
                isLoadingBranches = state.isLoadingBranches,
                branchesError = state.branchesError,
                prTemplates = state.prTemplates,
                isLoadingPrTemplates = state.isLoadingPrTemplates,
                isSubmitting = state.isCreatingPr,
                onRetryBranches = onRetryBranches,
                onCompareBranches = onCompareBranches,
                onBaseBranchChange = onBaseBranchChange,
                onOpenUrl = onOpenUrl,
                onUserClick = onUserClick,
                onCancel = onDismissComposer,
                onSubmit = onCreatePullRequest,
                savedReplies = savedReplies,
                onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
                composerSuggestions = composerSuggestions,
                isLoadingComposerSuggestions = isLoadingComposerSuggestions,
                onComposerTriggerChanged = onComposerTriggerChanged,
            )
        },
        itemContent = { pr ->
            RepoPullRequestRow(
                pr = pr,
                commentCount = state.commentCounts[pr.number] ?: 0,
                labelColors = labelColors,
                onClick = {
                    val targetRepo = pr.repoFullName.ifBlank { "$owner/$repoName" }
                    onOpenPr(targetRepo, pr.number)
                },
            )
        },
    )
}

@Composable
private fun CreatePullRequestSheetContent(
    repoFullName: String,
    defaultBranch: String,
    activeBranch: String,
    initialBaseBranch: String? = null,
    initialHeadBranch: String? = null,
    branches: List<RepoBranchItem>,
    isLoadingBranches: Boolean,
    branchesError: GitHubError?,
    prTemplates: List<PullRequestTemplate>,
    isLoadingPrTemplates: Boolean,
    isSubmitting: Boolean,
    onRetryBranches: () -> Unit,
    onCompareBranches: ((base: String, head: String) -> Unit)? = null,
    onBaseBranchChange: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: (title: String, body: String, head: String, base: String, draft: Boolean) -> Unit,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    composerSuggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingComposerSuggestions: Boolean = false,
    onComposerTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val branchNames =
        remember(branches, defaultBranch, activeBranch, initialBaseBranch, initialHeadBranch) {
            buildList {
                branches.forEach { add(it.name) }
                if (defaultBranch.isNotBlank() && none { it == defaultBranch }) add(defaultBranch)
                if (activeBranch.isNotBlank() && none { it == activeBranch }) add(activeBranch)
                if (!initialBaseBranch.isNullOrBlank() && none { it == initialBaseBranch }) add(initialBaseBranch)
                if (!initialHeadBranch.isNullOrBlank() && none { it == initialHeadBranch }) add(initialHeadBranch)
            }.distinct()
        }

    var baseBranch by rememberSaveable(defaultBranch, initialBaseBranch) {
        mutableStateOf(initialBaseBranch?.takeIf { it.isNotBlank() } ?: defaultBranch)
    }
    var headBranch by rememberSaveable(initialHeadBranch) {
        mutableStateOf(
            initialHeadBranch?.takeIf { it.isNotBlank() }
                ?: branchNames.firstOrNull { it != baseBranch }
                ?: activeBranch.takeIf { it.isNotBlank() && it != baseBranch }
                ?: "",
        )
    }
    var hasUserPickedHead by rememberSaveable(initialHeadBranch) {
        mutableStateOf(!initialHeadBranch.isNullOrBlank())
    }
    var title by rememberSaveable { mutableStateOf("") }
    val bodyState = rememberTextFieldState()
    var isDraft by rememberSaveable { mutableStateOf(false) }
    var selectedTemplatePath by rememberSaveable { mutableStateOf<String?>(null) }
    var lastAutoPrefilledBody by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingTemplateToApply by remember { mutableStateOf<PullRequestTemplate?>(null) }
    val bodyFocusRequester = remember { FocusRequester() }
    val baseWebUrl =
        remember(repoFullName, baseBranch, defaultBranch) {
            GitHubUrlBuilder.blobBaseUrlOrNull(
                repoFullName = repoFullName,
                ref = baseBranch.ifBlank { defaultBranch.ifBlank { "HEAD" } },
            )
        }

    LaunchedEffect(baseBranch) {
        if (baseBranch.isNotBlank()) {
            onBaseBranchChange(baseBranch)
        }
    }

    LaunchedEffect(prTemplates) {
        if (prTemplates.size == 1) {
            val single = prTemplates.first()
            val bodyText = bodyState.text.toString()
            val canAutoFill = bodyText.isBlank() || bodyText == lastAutoPrefilledBody
            if (canAutoFill && selectedTemplatePath != single.path) {
                bodyState.setTextAndPlaceCursorAtEnd(single.body)
                lastAutoPrefilledBody = single.body
                selectedTemplatePath = single.path
            }
        }
    }

    LaunchedEffect(branchNames, baseBranch) {
        if (!hasUserPickedHead && (headBranch.isBlank() || headBranch == baseBranch)) {
            val candidate = branchNames.firstOrNull { it != baseBranch }
            if (candidate != null) {
                headBranch = candidate
            }
        }
    }

    val applyPrTemplate: (PullRequestTemplate) -> Unit = { template ->
        bodyState.setTextAndPlaceCursorAtEnd(template.body)
        lastAutoPrefilledBody = template.body
        selectedTemplatePath = template.path
    }

    val requestPrTemplate: (PullRequestTemplate) -> Unit = { template ->
        val bodyText = bodyState.text.toString()
        val isUserEdited = bodyText.isNotBlank() && bodyText != lastAutoPrefilledBody
        if (isUserEdited) {
            pendingTemplateToApply = template
        } else {
            applyPrTemplate(template)
        }
    }

    if (pendingTemplateToApply != null) {
        LitHubDestructiveConfirmDialog(
            title = stringResource(R.string.repo_pr_composer_replace_title),
            message = stringResource(R.string.repo_pr_composer_replace_message),
            confirmLabel = stringResource(R.string.repo_pr_composer_replace_confirm),
            dismissLabel = stringResource(R.string.repo_action_cancel),
            onConfirm = {
                val next = pendingTemplateToApply
                pendingTemplateToApply = null
                if (next != null) applyPrTemplate(next)
            },
            onDismiss = { pendingTemplateToApply = null },
        )
    }

    val sameBranchError = headBranch.isNotBlank() && baseBranch.isNotBlank() && headBranch == baseBranch
    val bodyText = bodyState.text.toString()
    val isBodyEdited = bodyText.isNotBlank() && bodyText != lastAutoPrefilledBody
    val hasUnsavedChanges = title.isNotBlank() || isBodyEdited || isDraft
    val canSubmit =
        title.isNotBlank() &&
            headBranch.isNotBlank() &&
            baseBranch.isNotBlank() &&
            !sameBranchError &&
            !isSubmitting

    LitHubComposerScaffold(
        title = stringResource(R.string.repo_pr_composer_title),
        subtitle = repoFullName,
        hasUnsavedChanges = hasUnsavedChanges,
        isSubmitting = isSubmitting,
        onDismiss = onCancel,
        closeContentDescription = stringResource(R.string.repo_action_close),
        topBarBanner =
            if (isLoadingPrTemplates) {
                {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = extended.codeWell,
                    )
                }
            } else {
                null
            },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding(),
        ) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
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
                            label = stringResource(R.string.repo_pr_composer_base_label),
                            selectedBranch = baseBranch,
                            branches = branchNames,
                            isLoading = isLoadingBranches,
                            enabled = !isSubmitting,
                            onSelect = { baseBranch = it },
                            modifier = Modifier.weight(1f),
                        )
                        FlatBranchPickerField(
                            label = stringResource(R.string.repo_pr_composer_head_label),
                            selectedBranch =
                                headBranch.ifBlank { stringResource(R.string.repo_pr_composer_select_branch) },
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
                                text = branchesError.asString(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onRetryBranches, enabled = !isSubmitting) {
                                Text(stringResource(R.string.repo_action_retry))
                            }
                        }
                    } else if (sameBranchError) {
                        Text(
                            text = stringResource(R.string.repo_pr_composer_same_branch_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (!isLoadingBranches && branchNames.size <= 1) {
                        Text(
                            text = stringResource(R.string.repo_pr_composer_single_branch_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textTertiary,
                        )
                    }
                }

                LitHubOutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.repo_pr_composer_title_label)) },
                    placeholder = { Text(stringResource(R.string.repo_pr_composer_title_placeholder)) },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (prTemplates.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.repo_pr_composer_templates),
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.textTertiary,
                        )
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            prTemplates.forEach { template ->
                                val isSelected = selectedTemplatePath == template.path
                                val containerColor =
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        extended.surfaceInset
                                    }
                                val contentColor =
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                LitHubTouchTarget(
                                    onClick = { requestPrTemplate(template) },
                                    enabled = !isSubmitting,
                                ) {
                                    Row(
                                        modifier =
                                            Modifier
                                                .clip(LitHubControlShape)
                                                .background(containerColor)
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = LitHubIcons.Description,
                                            contentDescription = null,
                                            tint = contentColor,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = template.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = contentColor,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (onCompareBranches != null &&
                    baseBranch.isNotBlank() &&
                    headBranch.isNotBlank() &&
                    !sameBranchError
                ) {
                    TextButton(
                        onClick = { onCompareBranches(baseBranch, headBranch) },
                        enabled = !isSubmitting,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.CompareArrows,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.repo_pr_composer_compare_changes))
                    }
                }

                LitHubMarkdownComposer(
                    state = bodyState,
                    placeholder = stringResource(R.string.repo_pr_composer_body_placeholder),
                    enabled = !isSubmitting,
                    minEditorHeight = 96.dp,
                    focusRequester = bodyFocusRequester,
                    savedReplies = savedReplies,
                    showSavedRepliesAction = true,
                    onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
                    suggestions = composerSuggestions,
                    isLoadingSuggestions = isLoadingComposerSuggestions,
                    onTriggerChanged = onComposerTriggerChanged,
                    horizontalContentPadding = 0.dp,
                    baseWebUrl = baseWebUrl,
                    onLinkClick = onOpenUrl,
                    onUserClick = onUserClick,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier =
                        Modifier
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
                            text = stringResource(R.string.repo_pr_composer_draft_title),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.repo_pr_composer_draft_subtitle),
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
                        onClick = { onSubmit(title, bodyState.text.toString(), headBranch, baseBranch, isDraft) },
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
                        Text(
                            stringResource(
                                if (isDraft) {
                                    R.string.repo_pr_composer_create_draft
                                } else {
                                    R.string.repo_pr_composer_create
                                },
                            ),
                        )
                    }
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
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(LitHubControlShape)
                    .border(
                        width = 1.dp,
                        color = extended.cardBorder,
                        shape = LitHubControlShape,
                    ).clickable(enabled = enabled && branches.isNotEmpty()) { expanded = true }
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
                    trailingIcon =
                        if (branchName == selectedBranch) {
                            {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription =
                                        stringResource(DesignSystemR.string.designsystem_triage_selected_cd),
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

@Composable
private fun RepoPullRequestRow(
    pr: PullRequestDetail,
    commentCount: Int = 0,
    labelColors: Map<String, String> = emptyMap(),
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isDraft = pr.isDraft || pr.state == PrState.DRAFT
    val (statusLabel, statusBg, statusFg) =
        when (pr.state) {
            PrState.OPEN ->
                Triple(stringResource(R.string.repo_issue_status_open), extended.emeraldContainer, extended.emerald)
            PrState.DRAFT ->
                Triple(
                    stringResource(R.string.repo_pr_status_draft),
                    extended.surfaceInset,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
            PrState.MERGED ->
                Triple(stringResource(R.string.repo_pr_status_merged), extended.purpleContainer, extended.purple)
            PrState.CLOSED ->
                Triple(stringResource(R.string.repo_issue_status_closed), extended.coralContainer, extended.coral)
        }
    val relativeTime = rememberFormattedRelativeTime(pr.createdAtRelative)
    val effectiveComments = maxOf(commentCount, pr.comments.size)

    Row(
        modifier =
            Modifier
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
                        label = stringResource(R.string.repo_pr_status_draft),
                        containerColor = extended.surfaceInset,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val metaText =
                    remember(pr.number, pr.authorLogin) {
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

@Composable
internal fun RepoReleasesScreen(
    owner: String,
    repoName: String,
    branch: String,
    state: RepoReleasesSheetState,
    canManageReleases: Boolean = false,
    downloadsByUrlFlow: StateFlow<ImmutableMap<String, DownloadTask>>,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit = {},
    onDownloadAsset: (ReleaseAsset) -> Unit,
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onRetryDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onTagClick: (String) -> Unit = {},
    onUserClick: (String) -> Unit,
    onSelectRelease: (ReleaseItem) -> Unit = {},
    onDismissReleaseDetail: () -> Unit = {},
    onOpenCreateRelease: () -> Unit = {},
    onOpenEditRelease: (ReleaseItem) -> Unit = {},
    onDismissReleaseComposer: () -> Unit = {},
    onGenerateReleaseNotes: (tagName: String, onGenerated: (String) -> Unit) -> Unit = { _, _ -> },
    onSaveRelease: (
        editing: ReleaseItem?,
        tagName: String,
        name: String,
        body: String,
        draft: Boolean,
        prerelease: Boolean,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteRelease: (ReleaseItem) -> Unit = {},
    onDismiss: () -> Unit,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    composerSuggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingComposerSuggestions: Boolean = false,
    onComposerTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
) {
    val downloadsByUrl by downloadsByUrlFlow.collectAsStateWithLifecycle()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val baseRawImageUrl =
        remember(owner, repoName, branch, webBaseUrl) {
            val ref = branch.ifBlank { "HEAD" }
            GitHubUrlBuilder.rawBaseUrl(owner, repoName, ref, webBaseUrl = webBaseUrl)
        }
    val baseWebUrl =
        remember(owner, repoName, branch, webBaseUrl) {
            val ref = branch.ifBlank { "HEAD" }
            GitHubUrlBuilder.blobBaseUrl(owner, repoName, ref, webBaseUrl = webBaseUrl)
        }
    val latestReleaseId =
        remember(state.releases) {
            state.releases.firstOrNull { !it.isPrerelease && !it.isDraft }?.id
        }

    val releasesPaginationState =
        LitHubPaginationState(
            hasMore = state.hasMore,
            isLoading = state.isLoading,
            isLoadingMore = state.isLoadingMore,
            loadMoreError = state.loadMoreError,
        )
    LitHubPaginationEffect(
        listState = listState,
        itemCount = state.releases.size,
        state = releasesPaginationState,
        onLoadMore = onLoadMore,
        prefetchDistance = 3,
    )

    RepoSubpageScaffold(
        title = stringResource(R.string.repo_nav_releases),
        subtitle = "$owner/$repoName",
        onBack = onDismiss,
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        actions = {
            if (canManageReleases) {
                FilledTonalButton(
                    onClick = onOpenCreateRelease,
                    shape = LitHubControlShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors =
                        ButtonDefaults.filledTonalButtonColors(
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
                        text = stringResource(R.string.repo_releases_new),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isLoading && state.releases.isEmpty() -> LitHubListSkeleton(itemCount = 6)
                state.errorMessage != null && state.releases.isEmpty() ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                    ) {
                        LitHubErrorState(
                            error = state.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                state.releases.isEmpty() ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                    ) {
                        LitHubEmptyState(
                            title = stringResource(R.string.repo_releases_empty_title),
                            subtitle = stringResource(R.string.repo_releases_empty_subtitle),
                            icon = LitHubIcons.LocalOffer,
                        )
                    }
                else -> {
                    if (state.errorMessage != null) {
                        LitHubInlineStatusPill(
                            message = state.errorMessage.asString(),
                            onRetry = onRetry,
                            retryLabel = stringResource(R.string.repo_action_retry),
                        )
                    }
                    LazyColumn(
                        state = listState,
                        modifier =
                            Modifier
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
                                pageWebUrl =
                                    GitHubUrlBuilder.releaseTagUrl(
                                        owner = owner,
                                        repo = repoName,
                                        tag = release.tagName,
                                        webBaseUrl = webBaseUrl,
                                    ),
                                downloadsByUrl = downloadsByUrl,
                                onDownloadAsset = onDownloadAsset,
                                onPauseDownload = onPauseDownload,
                                onResumeDownload = onResumeDownload,
                                onRetryDownload = onRetryDownload,
                                onCancelDownload = onCancelDownload,
                                onOpenUrl = onOpenUrl,
                                onTagClick = onTagClick,
                                onUserClick = onUserClick,
                                onClick = { onSelectRelease(release) },
                            )
                            if (index < state.releases.lastIndex) {
                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                            }
                        }
                        litHubPaginationFooter(
                            state = releasesPaginationState,
                            onRetry = onLoadMore,
                            key = "releases-pagination-footer",
                            contentType = "pagination-footer",
                        )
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
            pageWebUrl =
                GitHubUrlBuilder.releaseTagUrl(
                    owner = owner,
                    repo = repoName,
                    tag = selectedRelease.tagName,
                    webBaseUrl = webBaseUrl,
                ),
            downloadsByUrl = downloadsByUrl,
            onDownloadAsset = onDownloadAsset,
            onPauseDownload = onPauseDownload,
            onResumeDownload = onResumeDownload,
            onRetryDownload = onRetryDownload,
            onCancelDownload = onCancelDownload,
            onOpenUrl = onOpenUrl,
            onTagClick = onTagClick,
            onUserClick = onUserClick,
            onEdit = { onOpenEditRelease(selectedRelease) },
            onDelete = { onDeleteRelease(selectedRelease) },
            onDismiss = onDismissReleaseDetail,
        )
    }

    if (state.isComposerOpen) {
        ReleaseComposerSheet(
            repoFullName = "$owner/$repoName",
            editingRelease = state.editingRelease,
            isSaving = state.isSavingRelease,
            isGeneratingNotes = state.isGeneratingNotes,
            onGenerateNotes = onGenerateReleaseNotes,
            onSave = { tagName, name, body, draft, prerelease ->
                onSaveRelease(state.editingRelease, tagName, name, body, draft, prerelease)
            },
            onDismiss = onDismissReleaseComposer,
            savedReplies = savedReplies,
            onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
            composerSuggestions = composerSuggestions,
            isLoadingComposerSuggestions = isLoadingComposerSuggestions,
            onComposerTriggerChanged = onComposerTriggerChanged,
            baseWebUrl = baseWebUrl,
            onOpenUrl = onOpenUrl,
            onUserClick = onUserClick,
        )
    }
}

@Composable
internal fun ReleaseCard(
    release: ReleaseItem,
    isLatest: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    pageWebUrl: String? = null,
    downloadsByUrl: Map<String, DownloadTask> = emptyMap(),
    onDownloadAsset: (ReleaseAsset) -> Unit,
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onRetryDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onTagClick: (String) -> Unit = {},
    onUserClick: (String) -> Unit,
    onClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val extended = LitHubTheme.extendedColors
    val publishedRelative = rememberFormattedRelativeTime(release.publishedAt)

    Column(
        modifier =
            Modifier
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
            ReleaseTagBadgesRow(
                release = release,
                isLatest = isLatest,
                horizontalSpacing = 8.dp,
                onTagClick = onTagClick,
                modifier = Modifier.weight(1f),
            )
            if (release.htmlUrl.isNotBlank()) {
                val externalUrlOpener = LocalExternalUrlOpener.current
                IconButton(
                    onClick = { externalUrlOpener?.invoke(release.htmlUrl) ?: onOpenUrl(release.htmlUrl) },
                ) {
                    Icon(
                        imageVector = LitHubIcons.OpenInNew,
                        contentDescription = stringResource(R.string.repo_releases_open_in_browser_cd),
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

        ReleaseAuthorMetaRow(
            authorLogin = release.authorLogin,
            publishedRelative = publishedRelative,
            onUserClick = onUserClick,
        )

        if (release.body.isNotBlank()) {
            val (previewMarkdown, isTruncated) =
                remember(release.body) {
                    val lines = release.body.lines()
                    val exceedsLines = lines.size > 12
                    val exceedsChars = release.body.length > 600
                    if (!exceedsLines && !exceedsChars) {
                        release.body to false
                    } else {
                        val lineCapped = if (exceedsLines) lines.take(12).joinToString("\n") else release.body
                        val charCapped =
                            if (lineCapped.length > 600) {
                                lineCapped.take(600).substringBeforeLast(
                                    '\n',
                                    missingDelimiterValue = lineCapped.take(600),
                                )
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
                pageWebUrl = pageWebUrl,
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
            )
            if (isTruncated) {
                Text(
                    text = stringResource(R.string.repo_releases_read_full_notes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (release.assets.isNotEmpty()) {
            Text(
                text = stringResource(R.string.repo_releases_assets_header, release.assets.size),
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(
                modifier =
                    Modifier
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
    val isPreviewableImage =
        remember(asset.name, asset.downloadUrl) {
            asset.downloadUrl.isNotBlank() && isImageFilePath(asset.name)
        }
    val activeTask = downloadTask?.takeIf { it.status != DownloadStatus.CANCELLED }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = asset.downloadUrl.isNotBlank()) {
                    when (activeTask?.status) {
                        DownloadStatus.RUNNING, DownloadStatus.QUEUED -> onPauseDownload(activeTask.id)
                        DownloadStatus.PAUSED -> onResumeDownload(activeTask.id)
                        DownloadStatus.FAILED -> onRetryDownload(activeTask.id)
                        else -> onDownloadAsset(asset)
                    }
                }.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector =
                    when (activeTask?.status) {
                        DownloadStatus.COMPLETED -> LitHubIcons.CheckCircle
                        DownloadStatus.PAUSED -> LitHubIcons.Pause
                        else -> LitHubIcons.Download
                    },
                contentDescription = stringResource(R.string.repo_releases_download_asset_cd, asset.name),
                tint =
                    when (activeTask?.status) {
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
                val subtitle =
                    when (activeTask?.status) {
                        DownloadStatus.QUEUED -> stringResource(R.string.repo_releases_download_preparing)
                        DownloadStatus.RUNNING -> {
                            val downloaded =
                                Formatter.formatShortFileSize(
                                    context,
                                    activeTask.downloadedBytes.coerceAtLeast(0L),
                                )
                            val total =
                                activeTask.totalBytes
                                    .takeIf { it > 0L }
                                    ?.let { Formatter.formatShortFileSize(context, it) }
                            val sizePart = if (total != null) "$downloaded / $total" else downloaded
                            listOfNotNull(
                                if (!activeTask.isIndeterminate) "${activeTask.progressPercent}%" else null,
                                sizePart,
                                activeTask.speedBytesPerSec
                                    .takeIf { it > 0L }
                                    ?.let { "${Formatter.formatShortFileSize(context, it)}/s" },
                                activeTask.threadCount.takeIf { it > 1 }?.let { "${it}T" },
                            ).joinToString(" · ")
                        }
                        DownloadStatus.PAUSED -> {
                            val downloaded =
                                Formatter.formatShortFileSize(
                                    context,
                                    activeTask.downloadedBytes.coerceAtLeast(0L),
                                )
                            val total =
                                activeTask.totalBytes
                                    .takeIf { it > 0L }
                                    ?.let { Formatter.formatShortFileSize(context, it) }
                            val sizePart = if (total != null) "$downloaded / $total" else downloaded
                            stringResource(
                                R.string.repo_releases_download_paused,
                                activeTask.progressPercent,
                                sizePart,
                            )
                        }
                        DownloadStatus.FAILED -> {
                            stringResource(
                                R.string.repo_releases_download_failed,
                                activeTask.errorMessage ?: stringResource(R.string.repo_releases_download_tap_to_retry),
                            )
                        }
                        DownloadStatus.COMPLETED -> {
                            val size =
                                activeTask.totalBytes
                                    .takeIf { it > 0L }
                                    ?.let { Formatter.formatShortFileSize(context, it) }
                                    ?: asset.sizeBytes
                                        .takeIf { it > 0L }
                                        ?.let { Formatter.formatShortFileSize(context, it) }
                            listOfNotNull(
                                stringResource(R.string.repo_releases_download_completed),
                                size,
                            ).joinToString(" · ")
                        }
                        else ->
                            listOfNotNull(
                                asset.sizeBytes.takeIf { it > 0L }?.let { Formatter.formatShortFileSize(context, it) },
                                pluralStringResource(
                                    R.plurals.repo_releases_download_count,
                                    asset.downloadCount,
                                    formatCompactCount(asset.downloadCount),
                                ),
                            ).joinToString(" · ")
                    }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color =
                        if (activeTask?.status == DownloadStatus.FAILED) {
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
                                contentDescription = stringResource(R.string.repo_releases_pause_asset_cd, asset.name),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        LitHubIconButton(
                            onClick = { onCancelDownload(activeTask.id) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = stringResource(R.string.repo_releases_cancel_asset_cd, asset.name),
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
                                contentDescription = stringResource(R.string.repo_releases_resume_asset_cd, asset.name),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        LitHubIconButton(
                            onClick = { onCancelDownload(activeTask.id) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = stringResource(R.string.repo_releases_cancel_asset_cd, asset.name),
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
                                contentDescription = stringResource(R.string.repo_releases_retry_asset_cd, asset.name),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        LitHubIconButton(
                            onClick = { onCancelDownload(activeTask.id) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = stringResource(R.string.repo_releases_cancel_asset_cd, asset.name),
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
                                text = stringResource(R.string.repo_releases_preview),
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
                                contentDescription =
                                    stringResource(R.string.repo_releases_open_asset_in_browser_cd, asset.name),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
        if (activeTask != null &&
            (
                activeTask.status == DownloadStatus.QUEUED ||
                    activeTask.status == DownloadStatus.RUNNING ||
                    activeTask.status == DownloadStatus.PAUSED
            )
        ) {
            if (activeTask.isIndeterminate && activeTask.status != DownloadStatus.PAUSED) {
                LinearProgressIndicator(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 26.dp, end = 8.dp),
                )
            } else {
                LinearProgressIndicator(
                    progress = { (activeTask.progressPercent / 100f).coerceIn(0f, 1f) },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 26.dp, end = 8.dp),
                )
            }
        }
    }
}

@Composable
internal fun ReleaseDetailSheet(
    release: ReleaseItem,
    isLatest: Boolean,
    canManageReleases: Boolean,
    isDeleting: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    pageWebUrl: String? = null,
    downloadsByUrl: Map<String, DownloadTask> = emptyMap(),
    onDownloadAsset: (ReleaseAsset) -> Unit,
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onRetryDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onTagClick: (String) -> Unit = {},
    onUserClick: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptics = rememberLitHubHaptics()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val publishedRelative = rememberFormattedRelativeTime(release.publishedAt)
    val releaseTitle = release.name.ifBlank { release.tagName }
    val shareTitle =
        stringResource(
            DesignSystemR.string.designsystem_share_chooser_title,
            releaseTitle,
        )
    val copiedValueFormat = stringResource(DesignSystemR.string.designsystem_clipboard_copied_value)
    val copyFailedMessage = stringResource(DesignSystemR.string.designsystem_clipboard_copy_failed)
    val releaseMarkdownBlocks =
        rememberParsedMarkdown(
            markdown = release.body,
            baseRawImageUrl = baseRawImageUrl,
            baseWebUrl = baseWebUrl,
        )
    val releaseDetailsState = rememberMarkdownDetailsState(release.id, release.tagName)
    var confirmDelete by remember { mutableStateOf(false) }
    var overflowExpanded by remember(release.id) { mutableStateOf(false) }

    val showReleaseTag =
        release.name.isNotBlank() &&
            release.tagName.isNotBlank() &&
            release.name != release.tagName

    LitHubFullScreenSheetScaffold(
        title = releaseTitle,
        subtitle = release.tagName.takeIf { showReleaseTag },
        subtitleStyle = MaterialTheme.typography.bodySmall,
        onBack = { if (!isDeleting) onDismiss() },
        navigationContentDescription = stringResource(R.string.repo_back_cd),
        navigationEnabled = !isDeleting,
        snackbarHost = { LitHubSnackbarHost(hostState = snackbarHostState) },
        actions = {
            if (canManageReleases) {
                IconButton(
                    onClick = onEdit,
                    enabled = !isDeleting,
                ) {
                    Icon(
                        imageVector = LitHubIcons.Edit,
                        contentDescription = stringResource(R.string.repo_releases_edit_cd),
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
                            contentDescription = stringResource(R.string.repo_releases_delete_cd),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (release.htmlUrl.isNotBlank()) {
                val externalUrlOpener = LocalExternalUrlOpener.current
                Box {
                    IconButton(onClick = { overflowExpanded = true }) {
                        Icon(
                            imageVector = LitHubIcons.MoreVert,
                            contentDescription =
                                stringResource(
                                    DesignSystemR.string.designsystem_action_more_options,
                                ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    LitHubDropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false },
                        offset = DpOffset((-12).dp, 4.dp),
                    ) {
                        LitHubDropdownMenuItem(
                            text = stringResource(DesignSystemR.string.designsystem_action_share),
                            leadingIcon = LitHubIcons.Share,
                            onClick = {
                                overflowExpanded = false
                                shareTextUrl(
                                    context = context,
                                    url = release.htmlUrl,
                                    title = shareTitle,
                                    subject = releaseTitle,
                                )
                            },
                        )
                        LitHubDropdownMenuItem(
                            text = stringResource(DesignSystemR.string.designsystem_action_copy_url),
                            leadingIcon = LitHubIcons.ContentCopy,
                            onClick = {
                                overflowExpanded = false
                                copyTextWithFeedback(
                                    context = context,
                                    request =
                                        ClipboardCopyRequest(
                                            label = resources.getString(R.string.repo_releases_clipboard_url_label),
                                            text = release.htmlUrl,
                                        ),
                                    messages =
                                        ClipboardFeedbackMessages(
                                            copied = String.format(copiedValueFormat, release.htmlUrl),
                                            failed = copyFailedMessage,
                                        ),
                                    feedbackHost =
                                        ClipboardFeedbackHost(
                                            coroutineScope,
                                            snackbarHostState,
                                            haptics,
                                        ),
                                )
                            },
                        )
                        LitHubDropdownMenuItem(
                            text =
                                stringResource(
                                    DesignSystemR.string.designsystem_action_open_in_browser,
                                ),
                            leadingIcon = LitHubIcons.OpenInNew,
                            onClick = {
                                overflowExpanded = false
                                externalUrlOpener?.invoke(release.htmlUrl) ?: onOpenUrl(release.htmlUrl)
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        val releaseListState = rememberLazyListState()
        val releaseKeyPrefix = "release_md_${release.id}"
        val webBaseUrl = LocalGitHubWebBaseUrl.current
        val onReleaseAnchorClick =
            rememberMarkdownAnchorNavigator(
                listState = releaseListState,
                blocks = releaseMarkdownBlocks,
                keyPrefix = releaseKeyPrefix,
                headerItemCount = { 1 },
                detailsState = releaseDetailsState,
            )
        LazyColumn(
            state = releaseListState,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        ) {
            item(key = "release_detail_header") {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ReleaseTagBadgesRow(
                        release = release,
                        isLatest = isLatest,
                        horizontalSpacing = 6.dp,
                        onTagClick = onTagClick,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    ReleaseAuthorMetaRow(
                        authorLogin = release.authorLogin,
                        publishedRelative = publishedRelative,
                        onUserClick = onUserClick,
                    )
                }
            }

            if (release.body.isNotBlank()) {
                litHubMarkdownItems(
                    blocks = releaseMarkdownBlocks,
                    keyPrefix = releaseKeyPrefix,
                    onLinkClick = onOpenUrl,
                    onUserClick = onUserClick,
                    onAnchorClick = onReleaseAnchorClick,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                    pageWebUrl = pageWebUrl,
                    webBaseUrl = webBaseUrl,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    detailsState = releaseDetailsState,
                )
            } else {
                item(key = "release_detail_no_notes") {
                    Text(
                        text = stringResource(R.string.repo_releases_no_notes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }

            if (release.assets.isNotEmpty()) {
                item(key = "release_detail_assets_header") {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.repo_releases_assets_header, release.assets.size),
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
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = if (isFirst) 12.dp else 0.dp)
                                .clip(LitHubCardShape)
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

    if (confirmDelete) {
        val label = release.name.ifBlank { release.tagName }
        LitHubDestructiveConfirmDialog(
            title = stringResource(R.string.repo_releases_delete_title),
            message = stringResource(R.string.repo_releases_delete_message, label),
            confirmLabel = stringResource(R.string.repo_action_delete),
            dismissLabel = stringResource(R.string.repo_action_cancel),
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
internal fun ReleaseComposerSheet(
    editingRelease: ReleaseItem?,
    isSaving: Boolean,
    isGeneratingNotes: Boolean,
    onGenerateNotes: (tagName: String, onGenerated: (String) -> Unit) -> Unit,
    onSave: (tagName: String, name: String, body: String, draft: Boolean, prerelease: Boolean) -> Unit,
    onDismiss: () -> Unit,
    repoFullName: String = "",
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    composerSuggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingComposerSuggestions: Boolean = false,
    onComposerTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    baseWebUrl: String? = null,
    onOpenUrl: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val releaseKey = editingRelease?.id
    val initialTagName = editingRelease?.tagName.orEmpty()
    val initialReleaseName = editingRelease?.name.orEmpty()
    val initialReleaseBody = editingRelease?.body.orEmpty()
    val initialIsDraft = editingRelease?.isDraft ?: false
    val initialIsPrerelease = editingRelease?.isPrerelease ?: false

    var tagName by rememberSaveable(releaseKey) { mutableStateOf(initialTagName) }
    var releaseName by rememberSaveable(releaseKey) { mutableStateOf(initialReleaseName) }
    val releaseBodyState =
        rememberSaveable(releaseKey, saver = TextFieldState.Saver) {
            TextFieldState(initialText = initialReleaseBody)
        }
    var isDraft by rememberSaveable(releaseKey) { mutableStateOf(initialIsDraft) }
    var isPrerelease by rememberSaveable(releaseKey) { mutableStateOf(initialIsPrerelease) }
    val isEditing = editingRelease != null
    val hasUnsavedChanges =
        tagName != initialTagName ||
            releaseName != initialReleaseName ||
            releaseBodyState.text.toString() != initialReleaseBody ||
            isDraft != initialIsDraft ||
            isPrerelease != initialIsPrerelease

    LitHubComposerScaffold(
        title = stringResource(if (isEditing) R.string.repo_releases_edit_title else R.string.repo_releases_new),
        subtitle = repoFullName.takeIf { it.isNotBlank() },
        hasUnsavedChanges = hasUnsavedChanges,
        isSubmitting = isSaving,
        onDismiss = onDismiss,
        closeContentDescription = stringResource(R.string.repo_action_close),
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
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
                label = { Text(stringResource(R.string.repo_releases_tag_label)) },
                placeholder = { Text(stringResource(R.string.repo_releases_tag_placeholder)) },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )

            LitHubOutlinedTextField(
                value = releaseName,
                onValueChange = { releaseName = it },
                label = { Text(stringResource(R.string.repo_releases_title_label)) },
                placeholder = { Text(stringResource(R.string.repo_releases_title_placeholder)) },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            )

            ReleaseNotesHeaderRow(
                canGenerate = tagName.isNotBlank() && !isSaving && !isGeneratingNotes,
                isGeneratingNotes = isGeneratingNotes,
                onGenerateClick = {
                    onGenerateNotes(tagName.trim()) { generated ->
                        appendGeneratedReleaseNotes(releaseBodyState, generated)
                    }
                },
            )

            LitHubMarkdownComposer(
                state = releaseBodyState,
                placeholder = stringResource(R.string.repo_releases_notes_placeholder),
                enabled = !isSaving,
                minEditorHeight = 160.dp,
                savedReplies = savedReplies,
                showSavedRepliesAction = true,
                onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
                suggestions = composerSuggestions,
                isLoadingSuggestions = isLoadingComposerSuggestions,
                onTriggerChanged = onComposerTriggerChanged,
                horizontalContentPadding = 0.dp,
                baseWebUrl = baseWebUrl,
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.repo_releases_save_as_draft),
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
                    text = stringResource(R.string.repo_releases_mark_prerelease),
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
                            releaseBodyState.text.toString().trim(),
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
                    Text(
                        stringResource(
                            if (isEditing) {
                                R.string.repo_releases_save_changes
                            } else if (isDraft) {
                                R.string.repo_releases_save_draft
                            } else {
                                R.string.repo_releases_publish
                            },
                        ),
                    )
                }
            }
        }
    }
}

private fun appendGeneratedReleaseNotes(
    state: TextFieldState,
    generated: String,
) {
    val currentText = state.text.toString()
    val updatedText =
        if (currentText.isBlank()) {
            generated
        } else {
            "${currentText.trimEnd()}\n\n$generated"
        }
    state.setTextAndPlaceCursorAtEnd(updatedText)
}

@Composable
private fun ReleaseNotesHeaderRow(
    canGenerate: Boolean,
    isGeneratingNotes: Boolean,
    onGenerateClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.repo_releases_notes_header),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = onGenerateClick,
            enabled = canGenerate,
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
            Text(stringResource(R.string.repo_releases_autogenerate_notes))
        }
    }
}

// --- 8. Contributors & Stargazers People Sheet ---

@Composable
internal fun RepoPeopleScreen(
    repoFullName: String,
    state: RepoPeopleSheetState,
    onSelectTab: (Int) -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    RepoSubpageScaffold(
        title = stringResource(R.string.repo_people_title),
        subtitle = repoFullName,
        onBack = onDismiss,
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            LitHubSegmentedControl(
                options =
                    listOf(
                        stringResource(R.string.repo_people_tab_contributors),
                        stringResource(R.string.repo_people_tab_stargazers),
                    ),
                selectedIndex = state.selectedTab,
                onSelect = onSelectTab,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            val isLoading = if (state.selectedTab == 0) state.isLoadingContributors else state.isLoadingStargazers
            val users = if (state.selectedTab == 0) state.contributors else state.stargazers

            when {
                isLoading && users.isEmpty() -> LitHubListSkeleton(itemCount = 7)
                state.errorMessage != null && users.isEmpty() ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                    ) {
                        LitHubErrorState(
                            error = state.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                users.isEmpty() ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                    ) {
                        LitHubEmptyState(
                            title =
                                stringResource(
                                    if (state.selectedTab == 0) {
                                        R.string.repo_people_empty_contributors_title
                                    } else {
                                        R.string.repo_people_empty_stargazers_title
                                    },
                                ),
                            subtitle =
                                stringResource(
                                    if (state.selectedTab == 0) {
                                        R.string.repo_people_empty_contributors_subtitle
                                    } else {
                                        R.string.repo_people_empty_stargazers_subtitle
                                    },
                                ),
                            icon = LitHubIcons.Group,
                        )
                    }
                else -> {
                    LazyColumn(
                        modifier =
                            Modifier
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
        modifier =
            Modifier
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
            val subtitle =
                listOf(user.name, user.bio)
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
        modifier =
            Modifier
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
                    text =
                        pluralStringResource(
                            R.plurals.repo_people_commits,
                            contributor.contributions,
                            formatCompactCount(contributor.contributions),
                        ),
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
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit = {},
    onRepoClick: (owner: String, name: String) -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val sortOptions = remember { RepoForksSort.entries }
    val sortLabels = sortOptions.map { stringResource(it.labelRes) }

    RepoSubpageScaffold(
        title = stringResource(R.string.repo_forks_title),
        subtitle = repoFullName,
        onBack = onDismiss,
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            LitHubSegmentedControl(
                options = sortLabels,
                selectedIndex = sortOptions.indexOf(state.selectedSort).coerceAtLeast(0),
                onSelect = { index -> onSelectSort(sortOptions[index]) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            when {
                state.isLoading && state.forks.isEmpty() -> LitHubListSkeleton(itemCount = 7)
                state.errorMessage != null && state.forks.isEmpty() ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                    ) {
                        LitHubErrorState(
                            error = state.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                state.forks.isEmpty() ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                    ) {
                        LitHubEmptyState(
                            title = stringResource(R.string.repo_forks_empty_title),
                            subtitle = stringResource(R.string.repo_forks_empty_subtitle),
                            icon = LitHubIcons.CallSplit,
                        )
                    }
                else -> {
                    val forksListState = rememberLazyListState()
                    val forksPaginationState =
                        LitHubPaginationState(
                            hasMore = state.hasMore,
                            isLoading = state.isLoading,
                            isLoadingMore = state.isLoadingMore,
                            loadMoreError = state.loadMoreError,
                        )
                    LitHubPaginationEffect(
                        listState = forksListState,
                        itemCount = state.forks.size,
                        state = forksPaginationState,
                        onLoadMore = onLoadMore,
                    )
                    LazyColumn(
                        state = forksListState,
                        modifier =
                            Modifier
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
                        litHubPaginationFooter(
                            state = forksPaginationState,
                            onRetry = onLoadMore,
                            key = "forks_loading_more",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseAuthorMetaRow(
    authorLogin: String,
    publishedRelative: String,
    onUserClick: (String) -> Unit,
) {
    val rawAuthor = authorLogin.trim()
    val clickableAuthor = rawAuthor.takeIf { it.isNotEmpty() && !it.equals("ghost", ignoreCase = true) }
    val hasPublished = publishedRelative.isNotBlank()
    if (rawAuthor.isEmpty() && !hasPublished) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (rawAuthor.isNotEmpty()) {
            Text(
                text = rawAuthor,
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    if (clickableAuthor != null) {
                        Modifier
                            .clip(LitHubControlShape)
                            .clickable { onUserClick(clickableAuthor) }
                    } else {
                        Modifier
                    },
            )
        }
        if (rawAuthor.isNotEmpty() && hasPublished) {
            Text(
                text = "·",
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (hasPublished) {
            Text(
                text = publishedRelative,
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun ReleaseTagBadgesRow(
    release: ReleaseItem,
    isLatest: Boolean,
    horizontalSpacing: Dp,
    onTagClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val clickableTag = release.tagName.trim().takeIf { it.isNotEmpty() && !release.isDraft }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
    ) {
        RepoMicroTag(
            label = release.tagName,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f, fill = false),
            onClick = clickableTag?.let { tag -> { onTagClick(tag) } },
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
                label = stringResource(R.string.repo_releases_badge_latest),
                containerColor = extended.emeraldContainer,
                contentColor = extended.emerald,
            )
        } else if (release.isPrerelease) {
            RepoMicroTag(
                label = stringResource(R.string.repo_releases_badge_prerelease),
                containerColor = extended.amberContainer,
                contentColor = extended.amber,
            )
        } else if (release.isDraft) {
            RepoMicroTag(
                label = stringResource(R.string.repo_pr_status_draft),
                containerColor = extended.surfaceInset,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
