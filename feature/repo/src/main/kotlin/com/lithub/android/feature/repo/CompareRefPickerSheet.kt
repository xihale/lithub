package com.lithub.android.feature.repo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubSearchField
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.designsystem.R as DesignSystemR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompareRefPickerSheet(
    isBase: Boolean,
    defaultBranch: String,
    state: RepoCompareSheetState,
    onRetryRefs: () -> Unit,
    onDismiss: () -> Unit,
    onSelectRef: (String) -> Unit,
) {
    val selectedRef = if (isBase) state.baseRef else state.headRef
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var selectedTab by remember(isBase) {
        mutableIntStateOf(
            if (state.tags.any { it.name == selectedRef } && state.branches.none { it.name == selectedRef }) 1 else 0,
        )
    }
    var searchQuery by remember(isBase) { mutableStateOf("") }
    val activeItems = if (selectedTab == 0) state.branches else state.tags
    val filteredItems =
        remember(activeItems, searchQuery) {
            val trimmed = searchQuery.trim()
            if (trimmed.isEmpty()) activeItems else activeItems.filter { it.name.contains(trimmed, ignoreCase = true) }
        }
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)

    LitHubModalBottomSheet(onDismiss, sheetState = sheetState, contentWindowInsets = { WindowInsets(0, 0, 0, 0) }) {
        Column(
            modifier = Modifier.fillMaxWidth().windowInsetsPadding(bottomInsets).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val titleRes =
                if (isBase) R.string.repo_compare_select_base_ref else R.string.repo_compare_select_compare_ref
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            CompareRefPickerTabs(state = state, selectedTab = selectedTab, onSelectTab = { selectedTab = it })
            if (activeItems.isNotEmpty()) {
                CompareRefFilterField(selectedTab = selectedTab, query = searchQuery) { searchQuery = it }
            }
            CompareRefPickerTabContent(
                selectedTab = selectedTab,
                selectedRef = selectedRef,
                defaultBranch = defaultBranch,
                items = filteredItems,
                hasUnfilteredItems = activeItems.isNotEmpty(),
                activeError = if (selectedTab == 0) state.branchesError else state.tagsError,
                isLoading = state.isLoadingRefs,
                onSelectRef = onSelectRef,
                onRetryRefs = onRetryRefs,
                onClearFilter = { searchQuery = "" },
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun CompareRefFilterField(
    selectedTab: Int,
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val placeholderRes =
        if (selectedTab == 0) {
            R.string.repo_branch_filter_branches_placeholder
        } else {
            R.string.repo_branch_filter_tags_placeholder
        }
    LitHubSearchField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = stringResource(placeholderRes),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
}

@Composable
private fun CompareRefPickerTabs(
    state: RepoCompareSheetState,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
) {
    val branchesLabel =
        if (state.branches.isNotEmpty()) {
            stringResource(R.string.repo_branches_tab_count, state.branches.size)
        } else {
            stringResource(R.string.repo_branches_tab)
        }
    val tagsLabel =
        if (state.tags.isNotEmpty()) {
            stringResource(R.string.repo_tags_tab_count, state.tags.size)
        } else {
            stringResource(R.string.repo_tags_tab)
        }
    LitHubSegmentedControl(
        options = listOf(branchesLabel, tagsLabel),
        selectedIndex = selectedTab,
        onSelect = onSelectTab,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun CompareRefPickerTabContent(
    selectedTab: Int,
    selectedRef: String,
    defaultBranch: String,
    items: List<RepoBranchItem>,
    hasUnfilteredItems: Boolean,
    activeError: GitHubError?,
    isLoading: Boolean,
    onSelectRef: (String) -> Unit,
    onRetryRefs: () -> Unit,
    onClearFilter: () -> Unit,
) {
    val isBranches = selectedTab == 0
    val tabIcon = if (isBranches) LitHubIcons.AccountTree else LitHubIcons.LocalOffer
    val retryLabel = stringResource(R.string.repo_action_retry)
    if (items.isEmpty()) {
        CompareRefPickerEmptyContent(
            isBranches = isBranches,
            hasUnfilteredItems = hasUnfilteredItems,
            activeError = activeError,
            isLoading = isLoading,
            retryLabel = retryLabel,
            onRetryRefs = onRetryRefs,
            onClearFilter = onClearFilter,
        )
        return
    }
    activeError?.let { LitHubInlineStatusPill(it.asString(), onRetry = onRetryRefs, retryLabel = retryLabel) }
    val colors = MaterialTheme.colorScheme
    val defaultBadge = stringResource(R.string.repo_branch_default_badge)
    val selectedCd = stringResource(DesignSystemR.string.designsystem_triage_selected_cd)
    val iconSize = Modifier.size(16.dp)
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
        itemsIndexed(
            items,
            key = { _, item -> "compare_ref_${selectedTab}_${item.name}" },
            contentType = { _, _ -> "compare_ref_row" },
        ) { _, item ->
            val isSelected = item.name == selectedRef
            val (iconTint, textColor) =
                if (isSelected) colors.primary to colors.primary else colors.onSurfaceVariant to colors.onSurface
            val mod = Modifier.fillMaxWidth().clickable { onSelectRef(item.name) }.padding(16.dp, 12.dp)
            Row(mod, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Icon(tabIcon, null, iconSize, iconTint)
                Text(
                    item.name,
                    Modifier.weight(1f),
                    textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = LitHubMonoMetaTextStyle,
                )
                if (isBranches && item.name == defaultBranch) {
                    Text(defaultBadge, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                if (isSelected) Icon(LitHubIcons.Check, selectedCd, iconSize, colors.primary)
            }
        }
    }
}

@Composable
private fun CompareRefPickerEmptyContent(
    isBranches: Boolean,
    hasUnfilteredItems: Boolean,
    activeError: GitHubError?,
    isLoading: Boolean,
    retryLabel: String,
    onRetryRefs: () -> Unit,
    onClearFilter: () -> Unit,
) {
    val tabIcon = if (isBranches) LitHubIcons.AccountTree else LitHubIcons.LocalOffer
    when {
        !hasUnfilteredItems && isLoading -> LitHubListSkeleton(itemCount = 4)
        !hasUnfilteredItems && activeError != null ->
            Box(Modifier.padding(horizontal = 16.dp)) {
                LitHubErrorState(error = activeError, retryLabel = retryLabel, onRetry = onRetryRefs)
            }
        hasUnfilteredItems -> {
            val noMatchTitleRes =
                if (isBranches) {
                    R.string.repo_branch_no_match_branches_title
                } else {
                    R.string.repo_branch_no_match_tags_title
                }
            Box(Modifier.padding(horizontal = 16.dp)) {
                LitHubEmptyState(
                    title = stringResource(noMatchTitleRes),
                    subtitle = stringResource(R.string.repo_branch_no_match_subtitle),
                    icon = tabIcon,
                    actionLabel = stringResource(R.string.repo_branch_clear_filter),
                    onAction = onClearFilter,
                )
            }
        }
        else -> {
            val (emptyTitleRes, emptySubtitleRes) =
                if (isBranches) {
                    R.string.repo_no_branches_title to R.string.repo_no_branches_subtitle
                } else {
                    R.string.repo_no_tags_title to R.string.repo_no_tags_subtitle
                }
            Box(Modifier.padding(horizontal = 16.dp)) {
                LitHubEmptyState(stringResource(emptyTitleRes), stringResource(emptySubtitleRes), icon = tabIcon)
            }
        }
    }
}
