package com.lithub.android.feature.repo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.SecurityAlertItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RepoSecurityUiState(
    val owner: String = "",
    val repo: String = "",
    val alerts: List<SecurityAlertItem> = emptyList(),
    val selectedSeverity: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isPermissionOrDisabledError: Boolean = false,
)

@HiltViewModel
class RepoSecurityViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RepoSecurityUiState())
    val uiState: StateFlow<RepoSecurityUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun bind(owner: String, repo: String) {
        val current = _uiState.value
        if (current.owner == owner && current.repo == repo &&
            (current.isLoading || current.alerts.isNotEmpty() || current.errorMessage != null || current.isPermissionOrDisabledError)
        ) {
            return
        }
        loadJob?.cancel()
        _uiState.value = RepoSecurityUiState(
            owner = owner,
            repo = repo,
            isLoading = true,
        )
        loadAlerts(owner, repo)
    }

    fun refresh() {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank()) return
        loadAlerts(state.owner, state.repo)
    }

    fun selectSeverity(severity: String?) {
        _uiState.update { it.copy(selectedSeverity = severity) }
    }

    private fun loadAlerts(owner: String, repo: String) {
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                isPermissionOrDisabledError = false,
            )
        }
        loadJob = viewModelScope.launch {
            repository.getDependabotAlerts(owner, repo).fold(
                onSuccess = { items ->
                    val sorted = items.sortedWith(
                        compareBy<SecurityAlertItem> { severityRank(it.severity) }
                            .thenByDescending { it.number },
                    )
                    _uiState.update {
                        it.copy(
                            alerts = sorted,
                            isLoading = false,
                            errorMessage = null,
                            isPermissionOrDisabledError = false,
                        )
                    }
                },
                onFailure = { error ->
                    val isPermissionOrDisabled = isDependabotPermissionOrDisabledError(error)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isPermissionOrDisabledError = isPermissionOrDisabled,
                            errorMessage = if (isPermissionOrDisabled) {
                                "Dependabot alerts are either disabled for this repository or your account does not have permission to view security alerts."
                            } else {
                                GitHubErrorFormatter.format(error)
                            },
                        )
                    }
                },
            )
        }
    }
}

private fun severityRank(severity: String): Int = when (severity.trim().lowercase()) {
    "critical" -> 0
    "high" -> 1
    "medium", "moderate" -> 2
    "low" -> 3
    else -> 4
}

private fun isDependabotPermissionOrDisabledError(error: Throwable): Boolean {
    val raw = buildString {
        append(error.message.orEmpty())
        append(' ')
        append(error.cause?.message.orEmpty())
    }.lowercase()
    return raw.contains("403") ||
        raw.contains("404") ||
        raw.contains("forbidden") ||
        raw.contains("dependabot") ||
        raw.contains("disabled") ||
        raw.contains("not enabled") ||
        raw.contains("resource not accessible") ||
        raw.contains("permission") ||
        raw.contains("must have admin") ||
        raw.contains("security_events")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoSecuritySheet(
    owner: String,
    repo: String,
    onDismiss: () -> Unit,
) {
    val viewModel: RepoSecurityViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val uriHandler = LocalUriHandler.current
    val extended = LitHubTheme.extendedColors
    val dependabotWebUrl = "https://github.com/$owner/$repo/security/dependabot"

    LaunchedEffect(owner, repo) {
        viewModel.bind(owner, repo)
    }

    val filteredAlerts = remember(uiState.alerts, uiState.selectedSeverity) {
        val filter = uiState.selectedSeverity ?: return@remember uiState.alerts
        uiState.alerts.filter { normalizeSeverityKey(it.severity) == filter }
    }

    val severityCounts = remember(uiState.alerts) {
        uiState.alerts.groupingBy { normalizeSeverityKey(it.severity) }.eachCount()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.BugReport,
                    contentDescription = null,
                    tint = extended.coral,
                    modifier = Modifier.size(20.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Security alerts",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$owner/$repo · Dependabot",
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { runCatching { uriHandler.openUri(dependabotWebUrl) } }) {
                    Icon(
                        imageVector = LitHubIcons.OpenInNew,
                        contentDescription = "Open Dependabot alerts in GitHub",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = "Close security alerts",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)

            if (uiState.alerts.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SecuritySeverityFilterChip(
                        label = "All (${uiState.alerts.size})",
                        selected = uiState.selectedSeverity == null,
                        onClick = { viewModel.selectSeverity(null) },
                    )
                    listOf("critical", "high", "medium", "low").forEach { key ->
                        val count = severityCounts[key] ?: 0
                        if (count > 0) {
                            SecuritySeverityFilterChip(
                                label = "${key.replaceFirstChar { it.uppercase() }} ($count)",
                                selected = uiState.selectedSeverity == key,
                                onClick = { viewModel.selectSeverity(key) },
                            )
                        }
                    }
                }
                LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
            }

            when {
                uiState.isLoading && uiState.alerts.isEmpty() -> {
                    LitHubListSkeleton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    )
                }

                uiState.isPermissionOrDisabledError -> {
                    DependabotPermissionState(
                        message = uiState.errorMessage.orEmpty(),
                        onOpenGitHub = { runCatching { uriHandler.openUri(dependabotWebUrl) } },
                        onRetry = viewModel::refresh,
                    )
                }

                uiState.errorMessage != null && uiState.alerts.isEmpty() -> {
                    LitHubErrorState(
                        title = "Couldn't load security alerts",
                        message = uiState.errorMessage.orEmpty(),
                        onRetry = viewModel::refresh,
                    )
                }

                uiState.alerts.isEmpty() -> {
                    LitHubEmptyState(
                        title = "No Dependabot alerts",
                        subtitle = "No known vulnerable dependencies were reported for this repository.",
                        icon = LitHubIcons.CheckCircleOutline,
                        actionLabel = "View on GitHub",
                        onAction = { runCatching { uriHandler.openUri(dependabotWebUrl) } },
                    )
                }

                filteredAlerts.isEmpty() -> {
                    LitHubEmptyState(
                        title = "No matching alerts",
                        subtitle = "There are no alerts with the selected severity.",
                        icon = LitHubIcons.CheckCircleOutline,
                        actionLabel = "Show all alerts",
                        onAction = { viewModel.selectSeverity(null) },
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(
                            items = filteredAlerts,
                            key = { "${it.number}-${it.packageName}" },
                        ) { alert ->
                            SecurityAlertRow(
                                alert = alert,
                                fallbackUrl = "$dependabotWebUrl/${alert.number}",
                                onOpenInGitHub = { url -> runCatching { uriHandler.openUri(url) } },
                            )
                            LitHubHairlineDivider()
                        }
                    }
                }
            }
        }
    }
}

private fun normalizeSeverityKey(severity: String): String = when (severity.trim().lowercase()) {
    "critical" -> "critical"
    "high" -> "high"
    "medium", "moderate" -> "medium"
    "low" -> "low"
    else -> severity.trim().lowercase()
}

@Composable
private fun SecuritySeverityFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        shape = RoundedCornerShape(8.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.primary,
            containerColor = extended.surfaceInset,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = extended.hairline,
            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        ),
    )
}

@Composable
private fun DependabotPermissionState(
    message: String,
    onOpenGitHub: () -> Unit,
    onRetry: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.Key,
            contentDescription = null,
            tint = extended.amber,
            modifier = Modifier.size(30.dp),
        )
        Text(
            text = "Dependabot alerts unavailable",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onOpenGitHub,
                shape = RoundedCornerShape(8.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Open in GitHub",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, extended.cardBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text(
                    text = "Try again",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun SecurityAlertRow(
    alert: SecurityAlertItem,
    fallbackUrl: String,
    onOpenInGitHub: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val targetUrl = alert.htmlUrl.ifBlank { fallbackUrl }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                SeverityPill(severity = alert.severity)
                if (alert.packageName.isNotBlank()) {
                    Text(
                        text = alert.packageName,
                        style = LitHubMonoMetaTextStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (alert.state.isNotBlank() && !alert.state.equals("open", ignoreCase = true)) {
                    LitHubStatusPill(
                        label = alert.state.replaceFirstChar { it.uppercase() },
                        tone = LitHubStatusTone.NEUTRAL,
                    )
                }
                Text(
                    text = "#${alert.number}",
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                )
            }
        }

        if (alert.summary.isNotBlank()) {
            Text(
                text = alert.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (!alert.vulnerableRange.isNullOrBlank() || !alert.patchedVersion.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(extended.surfaceInset)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!alert.vulnerableRange.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Vulnerable:",
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = alert.vulnerableRange.orEmpty(),
                            style = LitHubMonoMetaTextStyle,
                            color = extended.coral,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!alert.patchedVersion.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Patched in:",
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = alert.patchedVersion.orEmpty(),
                            style = LitHubMonoMetaTextStyle,
                            color = extended.emerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = { onOpenInGitHub(targetUrl) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Open in GitHub",
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = LitHubIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun SeverityPill(
    severity: String,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val normalized = normalizeSeverityKey(severity)
    val label = normalized.replaceFirstChar { it.uppercase() }.ifBlank { "Unknown" }
    val (containerColor, contentColor) = when (normalized) {
        "critical" -> extended.coral to Color.White
        "high" -> extended.coral.copy(alpha = 0.14f) to extended.coral
        "medium" -> extended.amber.copy(alpha = 0.16f) to extended.amber
        "low" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) to MaterialTheme.colorScheme.primary
        else -> extended.surfaceInset to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
        )
    }
}
