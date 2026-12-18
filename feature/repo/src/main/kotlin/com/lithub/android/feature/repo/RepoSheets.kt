package com.lithub.android.feature.repo

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLabelChip
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubNumericTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.UserSummary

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
            .clip(RoundedCornerShape(4.dp))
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
            .clip(RoundedCornerShape(12.dp))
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
                    .clip(RoundedCornerShape(9.dp))
                    .then(
                        if (selected) {
                            Modifier
                                .background(extended.cardSurface)
                                .border(0.5.dp, extended.cardBorder, RoundedCornerShape(9.dp))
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

// --- 1. Branch & Tag Switcher Sheet ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BranchTagSwitcherSheet(
    state: RepoBranchSheetState,
    activeBranch: String,
    defaultBranch: String,
    onSelectTab: (Int) -> Unit,
    onSelectRef: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Switch branch or tag",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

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
                        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                        ) {
                            itemsIndexed(
                                items = items,
                                key = { _, item -> "${state.selectedTab}_${item.name}" },
                            ) { index, item ->
                                BranchTagRow(
                                    item = item,
                                    isTag = state.selectedTab == 1,
                                    isSelected = item.name == activeBranch,
                                    isDefault = state.selectedTab == 0 && item.name == defaultBranch,
                                    onClick = { onSelectRef(item.name) },
                                )
                                if (index < items.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 46.dp, endIndent = 0.dp)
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
private fun BranchTagRow(
    item: RepoBranchItem,
    isTag: Boolean,
    isSelected: Boolean,
    isDefault: Boolean,
    onClick: () -> Unit,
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
    }
}


// --- 3. Repo Issues Sheet + New Issue Composer ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoIssuesScreen(
    owner: String,
    repoName: String,
    state: RepoIssuesSheetState,
    onSelectFilter: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenIssue: (Int) -> Unit,
    onOpenComposer: () -> Unit,
    onDismissComposer: () -> Unit,
    onCreateIssue: (title: String, body: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BackHandler(enabled = !state.isComposerOpen, onBack = onDismiss)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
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
                    FilledTonalButton(
                        onClick = onOpenComposer,
                        shape = RoundedCornerShape(10.dp),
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
                            text = "New",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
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
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)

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
                state.issues.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubEmptyState(
                        title = "No ${state.filterState} issues",
                        subtitle = "Issues for $owner/$repoName will appear here.",
                        icon = LitHubIcons.IssueOpened,
                        actionLabel = if (state.filterState == "open") "New Issue" else null,
                        onAction = if (state.filterState == "open") onOpenComposer else null,
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        itemsIndexed(
                            items = state.issues,
                            key = { _, issue -> issue.number },
                        ) { index, issue ->
                            RepoIssueRow(
                                issue = issue,
                                onClick = { onOpenIssue(issue.number) },
                            )
                            if (index < state.issues.lastIndex) {
                                LitHubHairlineDivider(startIndent = 42.dp, endIndent = 0.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.isComposerOpen) {
        val composerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!state.isCreatingIssue) onDismissComposer() },
            sheetState = composerSheetState,
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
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
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isClosed = issue.state.equals("closed", ignoreCase = true)
    val statusColor = if (isClosed) extended.purple else extended.emerald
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
                imageVector = LitHubIcons.IssueOpened,
                contentDescription = null,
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
                    LitHubLabelChip(name = label)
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
            LitHubAvatar(
                avatarUrl = issue.authorAvatarUrl,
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

@Composable
private fun NewIssueComposerContent(
    repoFullName: String,
    isSubmitting: Boolean,
    onCancel: () -> Unit,
    onSubmit: (title: String, body: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "New Issue",
                    style = MaterialTheme.typography.titleLarge,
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
            TextButton(
                onClick = onCancel,
                enabled = !isSubmitting,
            ) {
                Text("Cancel")
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            placeholder = { Text("Concise summary of the issue") },
            singleLine = true,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("Description (Markdown)") },
            placeholder = { Text("Steps to reproduce, context, or expected behavior...") },
            minLines = 4,
            maxLines = 8,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { onSubmit(title, body) },
                enabled = title.isNotBlank() && !isSubmitting,
                shape = RoundedCornerShape(12.dp),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Create Issue")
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
    state: RepoPullRequestsSheetState,
    onSelectFilter: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BackHandler(onBack = onDismiss)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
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
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)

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
                    LitHubEmptyState(
                        title = "No ${state.filterState} pull requests",
                        subtitle = "Pull requests for $owner/$repoName will appear here.",
                        icon = LitHubIcons.GitPullRequest,
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        itemsIndexed(
                            items = state.pullRequests,
                            key = { _, pr -> pr.number },
                        ) { index, pr ->
                            RepoPullRequestRow(
                                pr = pr,
                                onClick = {
                                    val targetRepo = pr.repoFullName.ifBlank { "$owner/$repoName" }
                                    onOpenPr(targetRepo, pr.number)
                                },
                            )
                            if (index < state.pullRequests.lastIndex) {
                                LitHubHairlineDivider(startIndent = 56.dp, endIndent = 0.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoPullRequestRow(
    pr: PullRequestDetail,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (statusLabel, statusBg, statusFg) = when (pr.state) {
        PrState.OPEN -> Triple("Open", extended.emeraldContainer, extended.emerald)
        PrState.DRAFT -> Triple("Draft", extended.surfaceInset, MaterialTheme.colorScheme.onSurfaceVariant)
        PrState.MERGED -> Triple("Merged", extended.purpleContainer, extended.purple)
        PrState.CLOSED -> Triple("Closed", extended.coralContainer, extended.coral)
    }
    val relativeTime = remember(pr.createdAtRelative) { formatRelativeTime(pr.createdAtRelative) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LitHubAvatar(
            avatarUrl = null,
            fallbackName = pr.authorLogin,
            size = 28.dp,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RepoMicroTag(
                    label = statusLabel,
                    containerColor = statusBg,
                    contentColor = statusFg,
                )
                val metaText = remember(pr.number, pr.authorLogin) {
                    listOf("#${pr.number}", pr.authorLogin).filter { it.isNotBlank() }.joinToString(" · ")
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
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
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val baseRawImageUrl = remember(owner, repoName, branch) {
        val ref = branch.ifBlank { "HEAD" }
        "https://raw.githubusercontent.com/$owner/$repoName/$ref/"
    }
    val baseWebUrl = remember(owner, repoName, branch) {
        val ref = branch.ifBlank { "HEAD" }
        "https://github.com/$owner/$repoName/blob/$ref/"
    }

    BackHandler(onBack = onDismiss)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
            when {
                state.isLoading -> LitHubListSkeleton(itemCount = 6)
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
                    val latestReleaseId = remember(state.releases) {
                        state.releases.firstOrNull { !it.isPrerelease && !it.isDraft }?.id
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        itemsIndexed(
                            items = state.releases,
                            key = { _, it -> it.id },
                        ) { index, release ->
                            ReleaseCard(
                                release = release,
                                isLatest = release.id == latestReleaseId,
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                                onOpenUrl = onOpenUrl,
                                onUserClick = onUserClick,
                            )
                            if (index < state.releases.lastIndex) {
                                LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseCard(
    release: ReleaseItem,
    isLatest: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
) {
    val context = LocalContext.current
    val extended = LitHubTheme.extendedColors
    val publishedRelative = remember(release.publishedAt) { formatRelativeTime(release.publishedAt) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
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
                    IconButton(
                        onClick = { onOpenUrl(release.htmlUrl) },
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
                LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                LitHubMarkdown(
                    markdown = release.body,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                    onLinkClick = onOpenUrl,
                    onUserClick = onUserClick,
                )
            }

            if (release.assets.isNotEmpty()) {
                LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                Text(
                    text = "ASSETS (${release.assets.size})",
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(extended.surfaceInset),
                ) {
                    release.assets.forEachIndexed { index, asset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = asset.downloadUrl.isNotBlank()) {
                                    onOpenUrl(asset.downloadUrl)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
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
                                val assetMeta = listOfNotNull(
                                    asset.sizeBytes.takeIf { it > 0L }?.let { Formatter.formatShortFileSize(context, it) },
                                    "${formatCompactCount(asset.downloadCount)} downloads",
                                ).joinToString(" · ")
                                Text(
                                    text = assetMeta,
                                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                    color = extended.textTertiary,
                                )
                            }
                        }
                        if (index < release.assets.lastIndex) {
                            LitHubHairlineDivider(startIndent = 38.dp, endIndent = 12.dp)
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

    BackHandler(onBack = onDismiss)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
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
                            text = "People",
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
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
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)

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
                        itemsIndexed(
                            items = users,
                            key = { _, user -> "${state.selectedTab}_${user.login}" },
                        ) { index, user ->
                            RepoUserRow(
                                user = user,
                                onClick = { onUserClick(user.login) },
                            )
                            if (index < users.lastIndex) {
                                LitHubHairlineDivider(startIndent = 64.dp, endIndent = 0.dp)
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

