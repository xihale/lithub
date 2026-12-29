package com.lithub.android.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.lithub.android.R
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.StringListSaver
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.security.AppLockManager
import com.lithub.android.security.AppLockState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

private val TrackedFilterSaver: Saver<TrackedFilter, String> =
    Saver(
        save = { it.name },
        restore = { saved -> TrackedFilter.entries.firstOrNull { it.name == saved } ?: TrackedFilter.ASSIGNED },
    )

private val TrackedItemKindSaver: Saver<TrackedItemKind, String> =
    Saver(
        save = { it.name },
        restore = { saved -> TrackedItemKind.entries.firstOrNull { it.name == saved } ?: TrackedItemKind.ALL },
    )

internal sealed interface MaintainedReposLoadState {
    data object Idle : MaintainedReposLoadState

    data object Loading : MaintainedReposLoadState

    data class Loaded(
        val repos: List<RepoSummary>,
    ) : MaintainedReposLoadState

    data object Error : MaintainedReposLoadState
}

@AndroidEntryPoint
class TrackedWidgetConfigActivity : AppCompatActivity() {
    @Inject
    lateinit var repository: LitHubRepository

    @Inject
    lateinit var userPreferencesDataStore: UserPreferencesDataStore

    @Inject
    lateinit var appLockManager: AppLockManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setWidgetConfigContent(
            userPreferencesDataStore = userPreferencesDataStore,
            appLockManager = appLockManager,
            expectedProvider = ComponentName(this, TrackedItemsWidgetReceiver::class.java),
        ) { appWidgetId, darkTheme ->
            var selectedFilter by rememberSaveable(appWidgetId, stateSaver = TrackedFilterSaver) {
                mutableStateOf(TrackedFilter.ASSIGNED)
            }
            var selectedKind by rememberSaveable(appWidgetId, stateSaver = TrackedItemKindSaver) {
                mutableStateOf(TrackedItemKind.ALL)
            }
            var selectedRepos by rememberSaveable(appWidgetId, stateSaver = StringListSaver) {
                mutableStateOf<List<String>>(emptyList())
            }
            var prefilledFromHub by rememberSaveable(appWidgetId) { mutableStateOf(false) }
            var hydratedWidgetId by rememberSaveable(appWidgetId) { mutableStateOf<Int?>(null) }
            var maintainedReposState by remember {
                mutableStateOf<MaintainedReposLoadState>(MaintainedReposLoadState.Idle)
            }
            var maintainedLoadAttempt by remember { mutableIntStateOf(0) }
            var isSaving by remember { mutableStateOf(false) }

            LaunchedEffect(appWidgetId) {
                if (hydratedWidgetId == appWidgetId) return@LaunchedEffect
                val savedFilter = userPreferencesDataStore.getWidgetTrackedFilter(appWidgetId)
                val savedKind = userPreferencesDataStore.getWidgetTrackedKind(appWidgetId)
                val savedRepos = userPreferencesDataStore.getWidgetTrackedRepos(appWidgetId)
                val hasSavedConfig = savedFilter != null || savedKind != null || !savedRepos.isNullOrEmpty()
                if (!hasSavedConfig) {
                    val preset = userPreferencesDataStore.consumePendingTrackedWidgetPreset()
                    if (preset != null) {
                        selectedFilter = preset.filter
                        selectedKind =
                            if (preset.filter == TrackedFilter.REVIEW_REQUESTED) {
                                TrackedItemKind.PR
                            } else {
                                preset.kind
                            }
                        prefilledFromHub = true
                    } else {
                        selectedFilter = TrackedFilter.ASSIGNED
                        selectedKind = TrackedItemKind.ALL
                        prefilledFromHub = false
                    }
                    selectedRepos = emptyList()
                } else {
                    selectedFilter = savedFilter ?: TrackedFilter.ASSIGNED
                    selectedKind =
                        if (selectedFilter == TrackedFilter.REVIEW_REQUESTED) {
                            TrackedItemKind.PR
                        } else {
                            savedKind ?: TrackedItemKind.ALL
                        }
                    selectedRepos = savedRepos.orEmpty()
                    prefilledFromHub = false
                }
                hydratedWidgetId = appWidgetId
            }

            LaunchedEffect(selectedFilter, maintainedLoadAttempt) {
                if (selectedFilter == TrackedFilter.MAINTAINED &&
                    maintainedReposState is MaintainedReposLoadState.Idle
                ) {
                    maintainedReposState = MaintainedReposLoadState.Loading
                    val result =
                        runCatching {
                            repository.fetchMaintainedRepos()
                        }.fold(
                            onSuccess = { it },
                            onFailure = { throwable ->
                                if (throwable is CancellationException) throw throwable
                                Result.failure(throwable)
                            },
                        )
                    maintainedReposState =
                        result.fold(
                            onSuccess = { MaintainedReposLoadState.Loaded(it) },
                            onFailure = { MaintainedReposLoadState.Error },
                        )
                }
            }

            TrackedWidgetConfigScreen(
                selectedFilter = selectedFilter,
                selectedKind = selectedKind,
                selectedRepos = selectedRepos,
                maintainedReposState = maintainedReposState,
                prefilledFromHub = prefilledFromHub,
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
                    selectedRepos =
                        if (exists) {
                            selectedRepos.filterNot { it.equals(repoFullName, ignoreCase = true) }
                        } else {
                            selectedRepos + repoFullName
                        }
                },
                onRetryMaintainedRepos = {
                    if (maintainedReposState !is MaintainedReposLoadState.Loading) {
                        maintainedReposState = MaintainedReposLoadState.Idle
                        maintainedLoadAttempt += 1
                    }
                },
                onClose = { finish() },
                onSave = {
                    if (!isSaving) {
                        isSaving = true
                        val kindToSave =
                            if (selectedFilter == TrackedFilter.REVIEW_REQUESTED) {
                                TrackedItemKind.PR
                            } else {
                                selectedKind
                            }
                        val reposToSave =
                            if (selectedFilter == TrackedFilter.MAINTAINED) {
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

    private fun isOwnedTrackedWidgetId(appWidgetId: Int): Boolean =
        isOwnedAppWidgetId(
            appWidgetManager = AppWidgetManager.getInstance(this),
            appWidgetId = appWidgetId,
            expectedProvider = ComponentName(this, TrackedItemsWidgetReceiver::class.java),
        )

    internal fun saveAndFinish(
        appWidgetId: Int,
        filter: TrackedFilter,
        kind: TrackedItemKind,
        watchedRepos: List<String>?,
    ) {
        if (appLockManager.lockState.value != AppLockState.Unlocked || !isOwnedTrackedWidgetId(appWidgetId)) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        lifecycleScope.launch {
            if (appLockManager.lockState.value != AppLockState.Unlocked || !isOwnedTrackedWidgetId(appWidgetId)) {
                setResult(Activity.RESULT_CANCELED)
                finish()
                return@launch
            }
            runCatching {
                userPreferencesDataStore.setWidgetTrackedFilter(appWidgetId, filter)
                userPreferencesDataStore.setWidgetTrackedKind(appWidgetId, kind)
                userPreferencesDataStore.saveWidgetTrackedRepos(appWidgetId, watchedRepos)
                val glanceId =
                    GlanceAppWidgetManager(this@TrackedWidgetConfigActivity)
                        .getGlanceIdBy(appWidgetId)
                TrackedItemsWidget().update(this@TrackedWidgetConfigActivity, glanceId)
            }.getOrElse { }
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
    maintainedReposState: MaintainedReposLoadState,
    prefilledFromHub: Boolean,
    isSaving: Boolean,
    initialPreviewDark: Boolean,
    onFilterSelected: (TrackedFilter) -> Unit,
    onKindSelected: (TrackedItemKind) -> Unit,
    onClearSelectedRepos: () -> Unit,
    onToggleRepo: (String) -> Unit,
    onRetryMaintainedRepos: () -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors
    val isReviewOnly = selectedFilter == TrackedFilter.REVIEW_REQUESTED
    val effectiveKind = if (isReviewOnly) TrackedItemKind.PR else selectedKind

    WidgetConfigScaffold(
        title = stringResource(R.string.widget_tracked_config_title),
        saveLabel = stringResource(R.string.widget_tracked_config_save),
        isSaving = isSaving,
        initialPreviewDark = initialPreviewDark,
        previewHint =
            if (prefilledFromHub) {
                stringResource(R.string.widget_tracked_config_preview_hint_prefilled)
            } else {
                stringResource(R.string.widget_tracked_config_preview_hint)
            },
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

        WidgetConfigEdgeHairline()
        Column(modifier = Modifier.fillMaxWidth()) {
            TrackedFilter.entries.forEachIndexed { index, filter ->
                val selected = filter == selectedFilter
                WidgetConfigOptionRow(
                    title =
                        when (filter) {
                            TrackedFilter.ASSIGNED -> stringResource(R.string.widget_tracked_filter_assigned)
                            TrackedFilter.REVIEW_REQUESTED -> stringResource(R.string.widget_tracked_filter_review)
                            TrackedFilter.AUTHORED -> stringResource(R.string.widget_tracked_filter_created)
                            TrackedFilter.MENTIONED -> stringResource(R.string.widget_tracked_filter_mentioned)
                            TrackedFilter.MAINTAINED -> stringResource(R.string.widget_tracked_filter_maintained)
                            TrackedFilter.PINNED -> stringResource(R.string.widget_tracked_filter_pinned)
                        },
                    isSelected = selected,
                    enabled = !isSaving,
                    onClick = {
                        if (!selected) {
                            haptics.segmentTick()
                            onFilterSelected(filter)
                        }
                    },
                )
                if (index < TrackedFilter.entries.lastIndex) {
                    WidgetConfigHairline()
                }
            }
        }
        WidgetConfigEdgeHairline()

        WidgetConfigSectionLabel(text = stringResource(R.string.widget_tracked_config_kind))

        LitHubSegmentedControl(
            options =
                listOf(
                    TrackedItemKind.ALL to stringResource(R.string.widget_tracked_kind_all),
                    TrackedItemKind.PR to stringResource(R.string.widget_tracked_kind_pr),
                    TrackedItemKind.ISSUE to stringResource(R.string.widget_tracked_kind_issue),
                ),
            selected = effectiveKind,
            onSelect = onKindSelected,
            modifier = Modifier.padding(horizontal = 16.dp),
            enabled = !isSaving,
            disabledValues =
                if (isReviewOnly) {
                    setOf(TrackedItemKind.ALL, TrackedItemKind.ISSUE)
                } else {
                    emptySet()
                },
        )

        if (isReviewOnly) {
            Text(
                text = stringResource(R.string.settings_widgets_preview_review_note),
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }

        if (selectedFilter == TrackedFilter.MAINTAINED) {
            WidgetConfigSectionLabel(
                text = stringResource(R.string.widget_tracked_config_repos),
                trailing =
                    if (selectedRepos.isNotEmpty()) {
                        stringResource(R.string.widget_tracked_config_repos_selected, selectedRepos.size)
                    } else {
                        null
                    },
            )

            WidgetConfigEdgeHairline()

            WidgetConfigOptionRow(
                title = stringResource(R.string.widget_tracked_config_repos_auto),
                subtitle = stringResource(R.string.widget_tracked_config_repos_auto_desc),
                isSelected = selectedRepos.isEmpty(),
                enabled = !isSaving,
                onClick = {
                    if (selectedRepos.isNotEmpty()) {
                        haptics.segmentTick()
                        onClearSelectedRepos()
                    }
                },
            )

            WidgetConfigHairline()

            when (maintainedReposState) {
                MaintainedReposLoadState.Idle,
                MaintainedReposLoadState.Loading,
                -> {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = stringResource(R.string.widget_tracked_config_repos_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textTertiary,
                        )
                    }
                }

                MaintainedReposLoadState.Error -> {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.ErrorOutline,
                            contentDescription = null,
                            tint = extended.coral,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.widget_tracked_config_repos_error_title),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.widget_tracked_config_repos_error_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.textTertiary,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                haptics.segmentTick()
                                onRetryMaintainedRepos()
                            },
                            enabled = !isSaving,
                            shape = LitHubControlShape,
                            border = BorderStroke(0.5.dp, extended.hairline),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.widget_tracked_config_repos_retry),
                                style =
                                    MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                            )
                        }
                    }
                }

                is MaintainedReposLoadState.Loaded -> {
                    val maintainedRepos = maintainedReposState.repos
                    if (maintainedRepos.isEmpty()) {
                        Text(
                            text = stringResource(R.string.widget_tracked_config_repos_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textTertiary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            maintainedRepos.forEachIndexed { index, repo ->
                                val checked = selectedRepos.any { it.equals(repo.fullName, ignoreCase = true) }
                                WidgetConfigOptionRow(
                                    title = repo.fullName,
                                    subtitle = repo.description.takeIf { it.isNotBlank() },
                                    isSelected = checked,
                                    enabled = !isSaving,
                                    showTrailingCheck = false,
                                    titleFontFamily = FontFamily.Monospace,
                                    onClick = {
                                        haptics.segmentTick()
                                        onToggleRepo(repo.fullName)
                                    },
                                    leading = {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    },
                                )
                                if (index < maintainedRepos.lastIndex) {
                                    WidgetConfigHairline()
                                }
                            }
                        }
                    }
                }
            }

            WidgetConfigEdgeHairline()
        }
    }
}
