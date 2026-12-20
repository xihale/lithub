package com.lithub.android.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.lithub.android.R
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.ThemeContrast
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class TrackedWidgetConfigActivity : ComponentActivity() {

    @Inject
    lateinit var repository: LitHubRepository

    @Inject
    lateinit var userPreferencesDataStore: UserPreferencesDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        enableEdgeToEdge()

        setContent {
            val themeMode by userPreferencesDataStore.themeMode
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val dynamicColor by userPreferencesDataStore.dynamicColor
                .collectAsStateWithLifecycle(initialValue = false)
            val pureBlackDarkMode by userPreferencesDataStore.pureBlackDarkMode
                .collectAsStateWithLifecycle(initialValue = false)
            val themeContrast by userPreferencesDataStore.themeContrast
                .collectAsStateWithLifecycle(initialValue = UserPreferencesDataStore.CONTRAST_STANDARD)

            var selectedFilter by remember { mutableStateOf(TrackedFilter.ASSIGNED) }
            var selectedKind by remember { mutableStateOf(TrackedItemKind.ALL) }
            var selectedRepos by remember { mutableStateOf<List<String>>(emptyList()) }
            var maintainedRepos by remember { mutableStateOf<List<RepoSummary>>(emptyList()) }
            var isLoadingMaintained by remember { mutableStateOf(false) }
            var maintainedLoaded by remember { mutableStateOf(false) }
            var isSaving by remember { mutableStateOf(false) }

            LaunchedEffect(appWidgetId) {
                selectedFilter = userPreferencesDataStore.getWidgetTrackedFilter(appWidgetId)
                    ?: TrackedFilter.ASSIGNED
                selectedKind = userPreferencesDataStore.getWidgetTrackedKind(appWidgetId)
                    ?: TrackedItemKind.ALL
                selectedRepos = userPreferencesDataStore.getWidgetTrackedRepos(appWidgetId).orEmpty()
            }

            LaunchedEffect(selectedFilter) {
                if (selectedFilter == TrackedFilter.MAINTAINED && !maintainedLoaded) {
                    isLoadingMaintained = true
                    val loaded = repository.fetchMaintainedRepos().getOrNull().orEmpty()
                    maintainedRepos = loaded
                    isLoadingMaintained = false
                    maintainedLoaded = true
                }
            }

            val darkTheme = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            LitHubTheme(
                darkTheme = darkTheme,
                dynamicColor = dynamicColor,
                pureBlackDarkMode = pureBlackDarkMode,
                themeContrast = ThemeContrast.fromStorageValue(themeContrast),
            ) {
                TrackedWidgetConfigScreen(
                    selectedFilter = selectedFilter,
                    selectedKind = selectedKind,
                    selectedRepos = selectedRepos,
                    maintainedRepos = maintainedRepos,
                    isLoadingMaintained = isLoadingMaintained,
                    isSaving = isSaving,
                    initialPreviewDark = darkTheme,
                    onFilterSelected = { filter ->
                        selectedFilter = filter
                        if (filter == TrackedFilter.REVIEW_REQUESTED) {
                            selectedKind = TrackedItemKind.PR
                        }
                    },
                    onKindSelected = { selectedKind = it },
                    onClearSelectedRepos = { selectedRepos = emptyList() },
                    onToggleRepo = { repoFullName ->
                        val exists = selectedRepos.any { it.equals(repoFullName, ignoreCase = true) }
                        selectedRepos = if (exists) {
                            selectedRepos.filterNot { it.equals(repoFullName, ignoreCase = true) }
                        } else {
                            selectedRepos + repoFullName
                        }
                    },
                    onClose = { finish() },
                    onSave = {
                        if (!isSaving) {
                            isSaving = true
                            val kindToSave = if (selectedFilter == TrackedFilter.REVIEW_REQUESTED) {
                                TrackedItemKind.PR
                            } else {
                                selectedKind
                            }
                            val reposToSave = if (selectedFilter == TrackedFilter.MAINTAINED) {
                                selectedRepos.takeIf { it.isNotEmpty() }
                            } else {
                                null
                            }
                            saveAndFinish(appWidgetId, selectedFilter, kindToSave, reposToSave)
                        }
                    },
                )
            }
        }
    }

    private fun saveAndFinish(
        appWidgetId: Int,
        filter: TrackedFilter,
        kind: TrackedItemKind,
        watchedRepos: List<String>?,
    ) {
        lifecycleScope.launch {
            runCatching {
                userPreferencesDataStore.setWidgetTrackedFilter(appWidgetId, filter)
                userPreferencesDataStore.setWidgetTrackedKind(appWidgetId, kind)
                userPreferencesDataStore.saveWidgetTrackedRepos(appWidgetId, watchedRepos)
                val glanceId = GlanceAppWidgetManager(this@TrackedWidgetConfigActivity)
                    .getGlanceIdBy(appWidgetId)
                TrackedItemsWidget().update(this@TrackedWidgetConfigActivity, glanceId)
            }
            val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(Activity.RESULT_OK, resultValue)
            finish()
        }
    }
}

@Composable
private fun TrackedWidgetConfigScreen(
    selectedFilter: TrackedFilter,
    selectedKind: TrackedItemKind,
    selectedRepos: List<String>,
    maintainedRepos: List<RepoSummary>,
    isLoadingMaintained: Boolean,
    isSaving: Boolean,
    initialPreviewDark: Boolean,
    onFilterSelected: (TrackedFilter) -> Unit,
    onKindSelected: (TrackedItemKind) -> Unit,
    onClearSelectedRepos: () -> Unit,
    onToggleRepo: (String) -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    val effectiveKind = if (selectedFilter == TrackedFilter.REVIEW_REQUESTED) {
        TrackedItemKind.PR
    } else {
        selectedKind
    }

    WidgetConfigScaffold(
        title = stringResource(R.string.widget_tracked_config_title),
        saveLabel = stringResource(R.string.widget_tracked_config_save),
        isSaving = isSaving,
        initialPreviewDark = initialPreviewDark,
        onClose = onClose,
        onSave = onSave,
        previewContent = { previewDark ->
            TrackedItemsPreviewCard(
                isDark = previewDark,
                filter = selectedFilter,
                kind = effectiveKind,
                watchedReposCount = if (selectedFilter == TrackedFilter.MAINTAINED) selectedRepos.size else 0,
            )
        },
    ) {
        WidgetConfigSectionLabel(text = stringResource(R.string.widget_tracked_config_filter))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TrackedFilter.entries.forEach { filter ->
                val selected = filter == selectedFilter
                WidgetConfigChoiceCard(
                    title = when (filter) {
                        TrackedFilter.ASSIGNED -> stringResource(R.string.widget_tracked_filter_assigned)
                        TrackedFilter.REVIEW_REQUESTED -> stringResource(R.string.widget_tracked_filter_review)
                        TrackedFilter.AUTHORED -> stringResource(R.string.widget_tracked_filter_created)
                        TrackedFilter.MENTIONED -> stringResource(R.string.widget_tracked_filter_mentioned)
                        TrackedFilter.MAINTAINED -> stringResource(R.string.widget_tracked_filter_maintained)
                        TrackedFilter.PINNED -> stringResource(R.string.widget_tracked_filter_pinned)
                    },
                    isSelected = selected,
                    enabled = !isSaving,
                    onClick = { onFilterSelected(filter) },
                    leading = {
                        RadioButton(
                            selected = selected,
                            onClick = { onFilterSelected(filter) },
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
        }

        if (selectedFilter != TrackedFilter.REVIEW_REQUESTED) {
            WidgetConfigSectionLabel(text = stringResource(R.string.widget_tracked_config_kind))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TrackedItemKind.entries.forEach { kind ->
                    val selected = kind == selectedKind
                    Surface(
                        onClick = { if (!isSaving) onKindSelected(kind) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = if (selected) {
                            null
                        } else {
                            BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                        },
                    ) {
                        Text(
                            text = when (kind) {
                                TrackedItemKind.ALL -> stringResource(R.string.widget_tracked_kind_all)
                                TrackedItemKind.PR -> stringResource(R.string.widget_tracked_kind_pr)
                                TrackedItemKind.ISSUE -> stringResource(R.string.widget_tracked_kind_issue)
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        if (selectedFilter == TrackedFilter.MAINTAINED) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.widget_tracked_config_repos),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (selectedRepos.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.widget_tracked_config_repos_selected, selectedRepos.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            WidgetConfigChoiceCard(
                title = stringResource(R.string.widget_tracked_config_repos_auto),
                subtitle = stringResource(R.string.widget_tracked_config_repos_auto_desc),
                isSelected = selectedRepos.isEmpty(),
                enabled = !isSaving,
                onClick = onClearSelectedRepos,
            )

            when {
                isLoadingMaintained -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = stringResource(R.string.widget_tracked_config_repos_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                maintainedRepos.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.widget_tracked_config_repos_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                }

                else -> {
                    val extended = LitHubTheme.extendedColors
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        maintainedRepos.forEach { repo ->
                            val checked = selectedRepos.any { it.equals(repo.fullName, ignoreCase = true) }
                            Surface(
                                shape = LitHubCardShape,
                                color = if (checked) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                } else {
                                    extended.cardSurface
                                },
                                tonalElevation = 0.dp,
                                border = BorderStroke(
                                    width = if (checked) 1.5.dp else 0.75.dp,
                                    color = if (checked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        extended.cardBorder
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(LitHubCardShape)
                                    .clickable(enabled = !isSaving) { onToggleRepo(repo.fullName) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { if (!isSaving) onToggleRepo(repo.fullName) },
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = repo.fullName,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (repo.description.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(1.dp))
                                            Text(
                                                text = repo.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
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
