package com.lithub.android.feature.pr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.LinkedIssueSummary
import com.lithub.android.core.model.SubIssuesSummary

internal fun formatLinkedReference(
    itemRepoFullName: String,
    number: Int,
    currentRepoFullName: String,
): String =
    if (itemRepoFullName.isBlank() || itemRepoFullName.equals(currentRepoFullName, ignoreCase = true)) {
        "#$number"
    } else {
        "$itemRepoFullName#$number"
    }

@Composable
internal fun ParentIssueBreadcrumb(
    parent: LinkedIssueSummary,
    currentRepoFullName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val refLabel = formatLinkedReference(parent.repoFullName, parent.number, currentRepoFullName)
    val labelText =
        buildParentBreadcrumbText(
            prefix = stringResource(R.string.pr_parent_issue_prefix),
            refLabel = refLabel,
            title = parent.title,
        )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.AccountTree,
                    contentDescription = null,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = stringResource(R.string.pr_open_parent_issue_cd),
                tint = extended.textTertiary,
                modifier = Modifier.size(16.dp),
            )
        }
        LitHubHairlineDivider()
    }
}

@Composable
private fun buildParentBreadcrumbText(
    prefix: String,
    refLabel: String,
    title: String,
): AnnotatedString {
    val extended = LitHubTheme.extendedColors
    val onSurface = MaterialTheme.colorScheme.onSurface
    return buildAnnotatedString {
        withStyle(SpanStyle(color = extended.textTertiary)) {
            append(prefix)
            append(' ')
        }
        withStyle(SpanStyle(color = onSurface, fontWeight = FontWeight.Medium)) {
            append(refLabel)
        }
        if (title.isNotBlank()) {
            withStyle(SpanStyle(color = extended.textTertiary)) {
                append(' ')
                append(title)
            }
        }
    }
}

@Composable
internal fun SubIssuesSection(
    summary: SubIssuesSummary,
    subIssues: List<LinkedIssueSummary>,
    currentRepoFullName: String,
    hasNextPage: Boolean,
    isLoadingMore: Boolean,
    loadMoreError: GitHubError?,
    onSubIssueClick: (LinkedIssueSummary) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (summary.total <= 0 && subIssues.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(true) }
    val total = summary.total.coerceAtLeast(subIssues.size)
    val completed = summary.completed.coerceIn(0, total)
    val progressFraction = if (total > 0) (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val remaining = (total - subIssues.size).coerceAtLeast(0)

    Column(modifier = modifier.fillMaxWidth()) {
        CollapsibleRelationshipHeader(
            icon = LitHubIcons.AccountTree,
            title = stringResource(R.string.pr_section_sub_issues),
            trailingMeta = pluralStringResource(R.plurals.pr_sub_issues_progress, total, completed, total),
            expanded = expanded,
            toggleContentDescription =
                stringResource(
                    if (expanded) R.string.pr_collapse_sub_issues_cd else R.string.pr_expand_sub_issues_cd,
                ),
            chevronLabel = "sub_issues_chevron",
            onToggle = { expanded = !expanded },
        )
        AnimatedVisibility(
            visible = expanded,
            enter = LitHubMotion.expandEnter(),
            exit = LitHubMotion.collapseExit(),
        ) {
            SubIssuesBody(
                progressFraction = progressFraction,
                subIssues = subIssues,
                currentRepoFullName = currentRepoFullName,
                hasNextPage = hasNextPage,
                remaining = remaining,
                isLoadingMore = isLoadingMore,
                loadMoreError = loadMoreError,
                onSubIssueClick = onSubIssueClick,
                onLoadMore = onLoadMore,
            )
        }
        LitHubHairlineDivider()
    }
}

@Composable
private fun SubIssuesBody(
    progressFraction: Float,
    subIssues: List<LinkedIssueSummary>,
    currentRepoFullName: String,
    hasNextPage: Boolean,
    remaining: Int,
    isLoadingMore: Boolean,
    loadMoreError: GitHubError?,
    onSubIssueClick: (LinkedIssueSummary) -> Unit,
    onLoadMore: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (progressFraction > 0f) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressFraction)
                            .clip(CircleShape)
                            .background(extended.emerald),
                )
            }
        }
        subIssues.forEachIndexed { index, subIssue ->
            if (index > 0) LitHubHairlineDivider()
            LinkedIssueRow(
                issue = subIssue,
                currentRepoFullName = currentRepoFullName,
                onClick = { onSubIssueClick(subIssue) },
            )
        }
        if (hasNextPage) {
            if (subIssues.isNotEmpty()) LitHubHairlineDivider()
            SubIssuesLoadMoreRow(
                remaining = remaining,
                isLoading = isLoadingMore,
                error = loadMoreError,
                onLoadMore = onLoadMore,
            )
        }
    }
}

@Composable
private fun SubIssuesLoadMoreRow(
    remaining: Int,
    isLoading: Boolean,
    error: GitHubError?,
    onLoadMore: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    if (error != null && !isLoading) {
        SubIssuesLoadMoreErrorRow(onRetry = onLoadMore)
        return
    }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(enabled = !isLoading, role = Role.Button, onClick = onLoadMore)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            Text(
                text = stringResource(R.string.pr_loading_more_sub_issues),
                style = MaterialTheme.typography.labelLarge,
                color = extended.textTertiary,
            )
        } else {
            val label =
                if (remaining > 0) {
                    pluralStringResource(R.plurals.pr_show_count_more_sub_issues, remaining, remaining)
                } else {
                    stringResource(R.string.pr_show_more_sub_issues)
                }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SubIssuesLoadMoreErrorRow(onRetry: () -> Unit) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.pr_sub_issues_load_more_error),
            style = MaterialTheme.typography.bodySmall,
            color = extended.coral,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry) {
            Text(text = stringResource(R.string.pr_action_retry))
        }
    }
}

@Composable
internal fun RelationshipsErrorStrip(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.pr_relationships_load_error),
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text(text = stringResource(R.string.pr_action_retry))
            }
        }
        LitHubHairlineDivider()
    }
}
