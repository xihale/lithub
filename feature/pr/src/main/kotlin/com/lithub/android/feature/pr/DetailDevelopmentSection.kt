package com.lithub.android.feature.pr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.LinkedIssueSummary
import com.lithub.android.core.model.LinkedPullRequestSummary
import com.lithub.android.core.model.PrState

@Composable
internal fun CollapsibleRelationshipHeader(
    icon: ImageVector,
    title: String,
    trailingMeta: String,
    expanded: Boolean,
    toggleContentDescription: String,
    chevronLabel: String,
    onToggle: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = LitHubMotion.spatialSpec(fast = true),
        label = chevronLabel,
    )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = extended.textTertiary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = trailingMeta,
            style = LitHubMetaTextStyle,
            color = extended.textTertiary,
            maxLines = 1,
        )
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = toggleContentDescription,
            tint = extended.textTertiary,
            modifier = Modifier.size(16.dp).rotate(chevronRotation),
        )
    }
}

@Composable
internal fun IssueDevelopmentSection(
    linkedPullRequests: List<LinkedPullRequestSummary>,
    currentRepoFullName: String,
    onPrClick: (LinkedPullRequestSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (linkedPullRequests.isEmpty()) return
    val countLabel =
        pluralStringResource(
            R.plurals.pr_development_linked_prs,
            linkedPullRequests.size,
            linkedPullRequests.size,
        )
    DevelopmentSectionContainer(countLabel = countLabel, modifier = modifier) {
        linkedPullRequests.forEachIndexed { index, pr ->
            if (index > 0) LitHubHairlineDivider()
            LinkedPullRequestRow(
                pr = pr,
                currentRepoFullName = currentRepoFullName,
                onClick = { onPrClick(pr) },
            )
        }
    }
}

@Composable
internal fun PrDevelopmentSection(
    closingIssues: List<LinkedIssueSummary>,
    currentRepoFullName: String,
    onIssueClick: (LinkedIssueSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (closingIssues.isEmpty()) return
    val countLabel =
        pluralStringResource(
            R.plurals.pr_development_closing_issues,
            closingIssues.size,
            closingIssues.size,
        )
    DevelopmentSectionContainer(countLabel = countLabel, modifier = modifier) {
        closingIssues.forEachIndexed { index, issue ->
            if (index > 0) LitHubHairlineDivider()
            LinkedIssueRow(
                issue = issue,
                currentRepoFullName = currentRepoFullName,
                onClick = { onIssueClick(issue) },
            )
        }
    }
}

@Composable
private fun DevelopmentSectionContainer(
    countLabel: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    Column(modifier = modifier.fillMaxWidth()) {
        CollapsibleRelationshipHeader(
            icon = LitHubIcons.CallSplit,
            title = stringResource(R.string.pr_section_development),
            trailingMeta = countLabel,
            expanded = expanded,
            toggleContentDescription =
                stringResource(
                    if (expanded) R.string.pr_collapse_development_cd else R.string.pr_expand_development_cd,
                ),
            chevronLabel = "development_chevron",
            onToggle = { expanded = !expanded },
        )
        AnimatedVisibility(
            visible = expanded,
            enter = LitHubMotion.expandEnter(),
            exit = LitHubMotion.collapseExit(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
        LitHubHairlineDivider()
    }
}

@Composable
internal fun LinkedIssueRow(
    issue: LinkedIssueSummary,
    currentRepoFullName: String,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isNotPlanned = issue.stateReason.equals("NOT_PLANNED", ignoreCase = true)
    val (icon, tint, stateCdRes) =
        when {
            !issue.isClosed -> Triple(LitHubIcons.IssueOpened, extended.emerald, R.string.pr_state_open_cd)
            isNotPlanned -> Triple(LitHubIcons.Close, extended.textTertiary, R.string.pr_state_closed_cd)
            else -> Triple(LitHubIcons.CheckCircle, extended.purple, R.string.pr_state_closed_cd)
        }
    LinkedRelationshipRow(
        icon = icon,
        iconTint = tint,
        iconContentDescription = stringResource(stateCdRes),
        title = issue.title,
        reference = formatLinkedReference(issue.repoFullName, issue.number, currentRepoFullName),
        onClick = onClick,
    )
}

@Composable
private fun LinkedPullRequestRow(
    pr: LinkedPullRequestSummary,
    currentRepoFullName: String,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (icon, tint, stateCdRes) =
        when {
            pr.state == PrState.MERGED ->
                Triple(LitHubIcons.GitMerge, extended.purple, R.string.pr_state_merged_cd)
            pr.state == PrState.CLOSED ->
                Triple(LitHubIcons.GitPullRequest, extended.coral, R.string.pr_state_closed_cd)
            pr.state == PrState.DRAFT || pr.isDraft ->
                Triple(LitHubIcons.GitPullRequest, extended.textTertiary, R.string.pr_state_draft_cd)
            else ->
                Triple(LitHubIcons.GitPullRequest, extended.emerald, R.string.pr_state_open_cd)
        }
    LinkedRelationshipRow(
        icon = icon,
        iconTint = tint,
        iconContentDescription = stringResource(stateCdRes),
        title = pr.title,
        reference = formatLinkedReference(pr.repoFullName, pr.number, currentRepoFullName),
        onClick = onClick,
    )
}

@Composable
private fun LinkedRelationshipRow(
    icon: ImageVector,
    iconTint: Color,
    iconContentDescription: String,
    title: String,
    reference: String,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = iconContentDescription,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = reference,
                style = LitHubMetaTextStyle.copy(fontFamily = LitHubMonoFamily),
                color = extended.textTertiary,
                maxLines = 1,
            )
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = stringResource(R.string.pr_open_linked_item_cd),
                tint = extended.textTertiary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
