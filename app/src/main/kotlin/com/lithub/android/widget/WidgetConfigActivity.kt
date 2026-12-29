package com.lithub.android.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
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
import com.lithub.android.core.designsystem.component.LitHubLiveRegionText
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.security.AppLockManager
import com.lithub.android.security.AppLockState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class WidgetConfigActivity : AppCompatActivity() {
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
            expectedProvider = ComponentName(this, RepoSpotlightWidgetReceiver::class.java),
        ) { appWidgetId, darkTheme ->
            WidgetConfigActivityContent(
                appWidgetId = appWidgetId,
                darkTheme = darkTheme,
                repository = repository,
                userPreferencesDataStore = userPreferencesDataStore,
                onClose = { finish() },
                onSave = { repoToSave ->
                    saveSelectionAndFinish(
                        appWidgetId = appWidgetId,
                        selectedRepoFullName = repoToSave,
                    )
                },
            )
        }
    }

    private fun isOwnedSpotlightWidgetId(appWidgetId: Int): Boolean =
        isOwnedAppWidgetId(
            appWidgetManager = AppWidgetManager.getInstance(this),
            appWidgetId = appWidgetId,
            expectedProvider = ComponentName(this, RepoSpotlightWidgetReceiver::class.java),
        )

    internal fun saveSelectionAndFinish(
        appWidgetId: Int,
        selectedRepoFullName: String?,
    ) {
        if (appLockManager.lockState.value != AppLockState.Unlocked || !isOwnedSpotlightWidgetId(appWidgetId)) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        lifecycleScope.launch {
            if (appLockManager.lockState.value != AppLockState.Unlocked || !isOwnedSpotlightWidgetId(appWidgetId)) {
                setResult(Activity.RESULT_CANCELED)
                finish()
                return@launch
            }
            runCatching {
                val normalized = selectedRepoFullName?.let(LitHubWidgetLogic::normalizeOwnerRepo)
                userPreferencesDataStore.setWidgetRepo(appWidgetId, normalized)
                val glanceId =
                    GlanceAppWidgetManager(this@WidgetConfigActivity)
                        .getGlanceIdBy(appWidgetId)
                RepoSpotlightWidget().update(this@WidgetConfigActivity, glanceId)
            }.getOrElse { }
            val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(Activity.RESULT_OK, resultValue)
            finish()
        }
    }
}

@Composable
private fun WidgetConfigActivityContent(
    appWidgetId: Int,
    darkTheme: Boolean,
    repository: LitHubRepository,
    userPreferencesDataStore: UserPreferencesDataStore,
    onClose: () -> Unit,
    onSave: (String?) -> Unit,
) {
    val allRepos by repository
        .observeAllRepos()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val pinnedRepoIds by repository
        .observePinnedRepoIds()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val pinnedRepos =
        remember(allRepos, pinnedRepoIds) {
            LitHubWidgetLogic.resolvePinnedRepos(all = allRepos, pinnedIds = pinnedRepoIds)
        }

    var manualInput by rememberSaveable(appWidgetId) { mutableStateOf("") }
    var hydratedWidgetId by rememberSaveable(appWidgetId) { mutableStateOf<Int?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(appWidgetId) {
        if (hydratedWidgetId == appWidgetId) return@LaunchedEffect
        val savedRepo =
            runCatching {
                userPreferencesDataStore.getWidgetRepo(appWidgetId)
            }.getOrNull()
        manualInput = savedRepo.orEmpty()
        hydratedWidgetId = appWidgetId
    }

    val displayRepos =
        remember(pinnedRepos, allRepos) {
            LitHubWidgetLogic.selectDisplayRepos(
                pinned = pinnedRepos,
                all = allRepos,
                limit = 50,
            )
        }

    WidgetConfigScreen(
        manualInput = manualInput,
        pinnedRepos = pinnedRepos,
        allRepos = allRepos,
        displayRepos = displayRepos,
        isSaving = isSaving,
        initialPreviewDark = darkTheme,
        onManualInputChange = { manualInput = it },
        onSelectRepo = { manualInput = it.orEmpty() },
        onClose = onClose,
        onSave = { repoToSave ->
            if (!isSaving) {
                isSaving = true
                onSave(repoToSave)
            }
        },
    )
}

internal data class SpotlightRepoInputState(
    val normalizedRepo: String?,
    val isBlank: Boolean,
    val isInvalid: Boolean,
    val canSave: Boolean,
)

internal fun resolveSpotlightRepoInputState(manualInput: String): SpotlightRepoInputState {
    val isBlank = manualInput.isBlank()
    val normalized = if (isBlank) null else LitHubWidgetLogic.normalizeOwnerRepo(manualInput)
    val isInvalid = !isBlank && normalized == null
    return SpotlightRepoInputState(
        normalizedRepo = normalized,
        isBlank = isBlank,
        isInvalid = isInvalid,
        canSave = !isInvalid,
    )
}

@Composable
private fun WidgetConfigScreen(
    manualInput: String,
    pinnedRepos: List<RepoSummary>,
    allRepos: List<RepoSummary>,
    displayRepos: List<RepoSummary>,
    isSaving: Boolean,
    initialPreviewDark: Boolean,
    onManualInputChange: (String) -> Unit,
    onSelectRepo: (String?) -> Unit,
    onClose: () -> Unit,
    onSave: (String?) -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors
    val inputState =
        remember(manualInput) {
            resolveSpotlightRepoInputState(manualInput)
        }
    val effectiveSelectedRepo = inputState.normalizedRepo
    val activeRepoName = effectiveSelectedRepo ?: displayRepos.firstOrNull()?.fullName
    val previewRepo =
        remember(activeRepoName, pinnedRepos, allRepos) {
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
        saveEnabled = inputState.canSave,
        initialPreviewDark = initialPreviewDark,
        previewHint = stringResource(R.string.widget_spotlight_config_preview_hint),
        onClose = onClose,
        onSave = {
            if (inputState.canSave) {
                onSave(effectiveSelectedRepo)
            }
        },
        previewContent = { previewDark ->
            Box(modifier = Modifier.width(204.dp)) {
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
            }
        },
    ) {
        WidgetConfigOptionRow(
            title = stringResource(R.string.widget_spotlight_config_auto),
            subtitle = stringResource(R.string.widget_spotlight_config_auto_desc),
            isSelected = inputState.isBlank,
            enabled = !isSaving,
            onClick = {
                if (!inputState.isBlank) {
                    haptics.segmentTick()
                    onSelectRepo(null)
                }
            },
        )

        WidgetConfigHairline()

        WidgetConfigSectionLabel(
            text = stringResource(R.string.widget_spotlight_config_custom),
        )

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
        ) {
            LitHubOutlinedTextField(
                value = manualInput,
                onValueChange = onManualInputChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSaving,
                singleLine = true,
                placeholder = {
                    Text(text = stringResource(R.string.widget_spotlight_config_custom_placeholder))
                },
                isError = inputState.isInvalid,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions =
                    KeyboardActions(
                        onDone = {
                            if (inputState.canSave && !isSaving) {
                                haptics.confirm()
                                onSave(effectiveSelectedRepo)
                            }
                        },
                    ),
            )
            if (inputState.isInvalid) {
                Spacer(modifier = Modifier.height(6.dp))
                LitHubLiveRegionText(
                    text = stringResource(R.string.widget_spotlight_config_custom_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.coral,
                )
            }
        }

        if (displayRepos.isNotEmpty()) {
            WidgetConfigSectionLabel(
                text = stringResource(R.string.widget_spotlight_config_cached_repos),
            )
            WidgetConfigEdgeHairline()
            Column(modifier = Modifier.fillMaxWidth()) {
                displayRepos.forEachIndexed { index, repo ->
                    val isSelected =
                        effectiveSelectedRepo != null &&
                            effectiveSelectedRepo.equals(repo.fullName, ignoreCase = true)
                    RepoOptionRow(
                        repo = repo,
                        isSelected = isSelected,
                        enabled = !isSaving,
                        onClick = {
                            if (!isSelected) {
                                haptics.segmentTick()
                                onSelectRepo(repo.fullName)
                            }
                        },
                    )
                    if (index < displayRepos.lastIndex) {
                        WidgetConfigHairline()
                    }
                }
            }
            WidgetConfigEdgeHairline()
        }
    }
}

@Composable
private fun RepoOptionRow(
    repo: RepoSummary,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val containerColor by animateColorAsState(
        targetValue =
            if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
            } else {
                Color.Transparent
            },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "widgetRepoRowBg",
    )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(containerColor)
                .clickable(enabled = enabled, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = repo.fullName,
                style =
                    MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                    ),
                color =
                    if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (repo.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = repo.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (repo.primaryLanguage.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val dotColor =
                            if (repo.languageColorHex != 0L) {
                                Color(repo.languageColorHex)
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        Box(
                            modifier =
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = repo.primaryLanguage,
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.textTertiary,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = LitHubIcons.Star,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = extended.textTertiary,
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = LitHubWidgetLogic.formatCompactCount(repo.starsCount),
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = extended.textTertiary,
                    )
                }
            }
        }
        if (isSelected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = LitHubIcons.Check,
                contentDescription = stringResource(R.string.widget_config_selected),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

internal fun isValidOwnerRepo(input: String): Boolean = LitHubWidgetLogic.isValidOwnerRepo(input)
