package com.lithub.android.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.lithub.android.R
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.ThemeContrast
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class WidgetConfigActivity : ComponentActivity() {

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
            val pinnedRepos by repository.observePinnedRepos()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val allRepos by repository.observeAllRepos()
                .collectAsStateWithLifecycle(initialValue = emptyList())

            var selectedRepoFullName by remember { mutableStateOf<String?>(null) }
            var isSaving by remember { mutableStateOf(false) }

            LaunchedEffect(appWidgetId) {
                selectedRepoFullName = runCatching {
                    userPreferencesDataStore.getWidgetRepo(appWidgetId)
                }.getOrNull()
            }

            val displayRepos = remember(pinnedRepos, allRepos) {
                LitHubWidgetLogic.selectDisplayRepos(
                    pinned = pinnedRepos,
                    all = allRepos,
                    limit = 50,
                )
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
                WidgetConfigScreen(
                    selectedRepoFullName = selectedRepoFullName,
                    pinnedRepos = pinnedRepos,
                    allRepos = allRepos,
                    displayRepos = displayRepos,
                    isSaving = isSaving,
                    initialPreviewDark = darkTheme,
                    onSelectRepo = { selectedRepoFullName = it },
                    onClose = { finish() },
                    onSave = { repoToSave ->
                        if (!isSaving) {
                            isSaving = true
                            saveSelectionAndFinish(
                                appWidgetId = appWidgetId,
                                selectedRepoFullName = repoToSave,
                            )
                        }
                    },
                )
            }
        }
    }

    private fun saveSelectionAndFinish(
        appWidgetId: Int,
        selectedRepoFullName: String?,
    ) {
        lifecycleScope.launch {
            runCatching {
                val normalized = selectedRepoFullName?.let(LitHubWidgetLogic::normalizeOwnerRepo)
                userPreferencesDataStore.setWidgetRepo(appWidgetId, normalized)
                val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity)
                    .getGlanceIdBy(appWidgetId)
                RepoSpotlightWidget().update(this@WidgetConfigActivity, glanceId)
            }
            val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(Activity.RESULT_OK, resultValue)
            finish()
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    selectedRepoFullName: String?,
    pinnedRepos: List<RepoSummary>,
    allRepos: List<RepoSummary>,
    displayRepos: List<RepoSummary>,
    isSaving: Boolean,
    initialPreviewDark: Boolean,
    onSelectRepo: (String?) -> Unit,
    onClose: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var manualInput by remember(selectedRepoFullName) {
        mutableStateOf(selectedRepoFullName.orEmpty())
    }
    val extended = LitHubTheme.extendedColors
    val normalizedInput = remember(manualInput) {
        LitHubWidgetLogic.normalizeOwnerRepo(manualInput)
    }
    val isManualValid = normalizedInput != null
    val activeRepoName = selectedRepoFullName ?: displayRepos.firstOrNull()?.fullName
    val previewRepo = remember(activeRepoName, pinnedRepos, allRepos) {
        if (!activeRepoName.isNullOrBlank()) {
            LitHubWidgetLogic.resolveConfiguredRepo(
                configuredRepoFullName = activeRepoName,
                pinned = pinnedRepos,
                all = allRepos,
            )
        } else {
            null
        }
    }

    WidgetConfigScaffold(
        title = stringResource(R.string.widget_spotlight_config_title),
        saveLabel = stringResource(R.string.widget_tracked_config_save),
        isSaving = isSaving,
        initialPreviewDark = initialPreviewDark,
        onClose = onClose,
        onSave = { onSave(selectedRepoFullName) },
        previewContent = { previewDark ->
            if (previewRepo != null) {
                RepoSpotlightPreviewCard(
                    isDark = previewDark,
                    repoFullName = previewRepo.fullName,
                    stars = previewRepo.starsCount,
                    openIssues = previewRepo.openIssuesCount,
                    forks = previewRepo.forksCount,
                    primaryLanguage = previewRepo.primaryLanguage,
                    languageColorHex = previewRepo.languageColorHex,
                )
            } else if (!activeRepoName.isNullOrBlank()) {
                RepoSpotlightPreviewCard(
                    isDark = previewDark,
                    repoFullName = activeRepoName,
                    stars = null,
                    openIssues = null,
                    forks = null,
                    primaryLanguage = "",
                    languageColorHex = 0L,
                )
            } else {
                RepoSpotlightPreviewCard(
                    isDark = previewDark,
                    repoFullName = "lithub/android",
                )
            }
        },
    ) {
        WidgetConfigChoiceCard(
            title = stringResource(R.string.widget_spotlight_config_auto),
            subtitle = stringResource(R.string.widget_spotlight_config_auto_desc),
            isSelected = selectedRepoFullName.isNullOrBlank(),
            enabled = !isSaving,
            onClick = { onSelectRepo(null) },
        )

        Surface(
            shape = LitHubCardShape,
            color = extended.cardSurface,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, extended.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = stringResource(R.string.widget_spotlight_config_custom),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LitHubOutlinedTextField(
                        value = manualInput,
                        onValueChange = { manualInput = it },
                        modifier = Modifier.weight(1f),
                        enabled = !isSaving,
                        singleLine = true,
                        placeholder = {
                            Text(text = stringResource(R.string.widget_spotlight_config_custom_placeholder))
                        },
                        isError = manualInput.isNotBlank() && !isManualValid,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val normalized = normalizedInput
                                if (normalized != null && !isSaving) {
                                    onSelectRepo(normalized)
                                }
                            },
                        ),
                    )
                    Button(
                        onClick = {
                            val normalized = normalizedInput
                            if (normalized != null) {
                                onSelectRepo(normalized)
                            }
                        },
                        enabled = isManualValid && !isSaving,
                    ) {
                        Text(text = stringResource(R.string.widget_config_apply))
                    }
                }
                if (manualInput.isNotBlank() && !isManualValid) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.widget_spotlight_config_custom_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        if (displayRepos.isNotEmpty()) {
            WidgetConfigSectionLabel(
                text = stringResource(R.string.widget_spotlight_config_cached_repos),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                displayRepos.forEach { repo ->
                    val isSelected = selectedRepoFullName != null &&
                        selectedRepoFullName.equals(repo.fullName, ignoreCase = true)
                    RepoOptionCard(
                        repo = repo,
                        isSelected = isSelected,
                        enabled = !isSaving,
                        onClick = { onSelectRepo(repo.fullName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RepoOptionCard(
    repo: RepoSummary,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
    } else {
        extended.cardSurface
    }
    Surface(
        shape = LitHubCardShape,
        color = containerColor,
        tonalElevation = 0.dp,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 0.75.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else extended.cardBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(LitHubCardShape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = repo.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (repo.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = repo.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (repo.primaryLanguage.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val dotColor = if (repo.languageColorHex != 0L) {
                                Color(repo.languageColorHex)
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = repo.primaryLanguage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = LitHubIcons.Star,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = LitHubWidgetLogic.formatCompactCount(repo.starsCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (isSelected) {
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = LitHubIcons.Check,
                    contentDescription = stringResource(R.string.widget_config_selected),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

internal fun isValidOwnerRepo(input: String): Boolean =
    LitHubWidgetLogic.isValidOwnerRepo(input)
