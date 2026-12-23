package com.lithub.android.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.lithub.android.R
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.ThemeContrast
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.security.AppLockManager
import com.lithub.android.security.AppLockOverlay
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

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
        setResult(Activity.RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (!isOwnedTrackedWidgetId(appWidgetId)) {
            finish()
            return
        }

        appLockManager.attachToProcessLifecycle()
        observePrivacyScreenFlag()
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
            val isAppLocked by appLockManager.isLocked.collectAsStateWithLifecycle()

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
                if (isAppLocked) {
                    AppLockOverlay(
                        activity = this@TrackedWidgetConfigActivity,
                        onUnlocked = { appLockManager.unlock() },
                    )
                } else {
                    TrackedWidgetConfigUnlockedContent(
                        appWidgetId = appWidgetId,
                        repository = repository,
                        userPreferencesDataStore = userPreferencesDataStore,
                        darkTheme = darkTheme,
                        onClose = { finish() },
                        onSave = { filter, kind, watchedRepos ->
                            saveAndFinish(appWidgetId, filter, kind, watchedRepos)
                        },
                    )
                }
            }
        }
    }

    private fun observePrivacyScreenFlag() {
        lifecycleScope.launch {
            userPreferencesDataStore.privacyScreenEnabled
                .distinctUntilChanged()
                .collect { enabled ->
                    applyPrivacyScreenFlag(window, enabled)
                }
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
        if (appLockManager.isLocked.value || !isOwnedTrackedWidgetId(appWidgetId)) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        lifecycleScope.launch {
            if (appLockManager.isLocked.value || !isOwnedTrackedWidgetId(appWidgetId)) {
                setResult(Activity.RESULT_CANCELED)
                finish()
                return@launch
            }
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
private fun TrackedWidgetConfigUnlockedContent(
    appWidgetId: Int,
    repository: LitHubRepository,
    userPreferencesDataStore: UserPreferencesDataStore,
    darkTheme: Boolean,
    onClose: () -> Unit,
    onSave: (TrackedFilter, TrackedItemKind, List<String>?) -> Unit,
) {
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
        onClose = onClose,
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
                onSave(selectedFilter, kindToSave, reposToSave)
            }
        },
    )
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
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors
    val isReviewOnly = selectedFilter == TrackedFilter.REVIEW_REQUESTED
    val effectiveKind = if (isReviewOnly) TrackedItemKind.PR else selectedKind

    WidgetConfigScaffold(
        title = stringResource(R.string.widget_tracked_config_title),
        saveLabel = stringResource(R.string.widget_tracked_config_save),
        isSaving = isSaving,
        initialPreviewDark = initialPreviewDark,
        previewHint = stringResource(R.string.widget_tracked_config_preview_hint),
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

        WidgetConfigSegmentedControl(
            options = listOf(
                TrackedItemKind.ALL to stringResource(R.string.widget_tracked_kind_all),
                TrackedItemKind.PR to stringResource(R.string.widget_tracked_kind_pr),
                TrackedItemKind.ISSUE to stringResource(R.string.widget_tracked_kind_issue),
            ),
            selected = effectiveKind,
            disabledValues = if (isReviewOnly) {
                setOf(TrackedItemKind.ALL, TrackedItemKind.ISSUE)
            } else {
                emptySet()
            },
            enabled = !isSaving,
            onSelect = { kind ->
                if (kind != effectiveKind) {
                    haptics.segmentTick()
                    onKindSelected(kind)
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp),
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
                trailing = if (selectedRepos.isNotEmpty()) {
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

            when {
                isLoadingMaintained -> {
                    Row(
                        modifier = Modifier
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

                maintainedRepos.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.widget_tracked_config_repos_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textTertiary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }

                else -> {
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

            WidgetConfigEdgeHairline()
        }
    }
}
