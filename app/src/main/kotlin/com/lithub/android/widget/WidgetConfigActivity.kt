package com.lithub.android.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.ThemeContrast
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.security.AppLockManager
import com.lithub.android.security.AppLockOverlay
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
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
        setResult(Activity.RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (!isOwnedSpotlightWidgetId(appWidgetId)) {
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
                        activity = this@WidgetConfigActivity,
                        onUnlocked = { appLockManager.unlock() },
                    )
                } else {
                    WidgetConfigUnlockedContent(
                        appWidgetId = appWidgetId,
                        repository = repository,
                        userPreferencesDataStore = userPreferencesDataStore,
                        darkTheme = darkTheme,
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
        if (appLockManager.isLocked.value || !isOwnedSpotlightWidgetId(appWidgetId)) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        lifecycleScope.launch {
            if (appLockManager.isLocked.value || !isOwnedSpotlightWidgetId(appWidgetId)) {
                setResult(Activity.RESULT_CANCELED)
                finish()
                return@launch
            }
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
private fun WidgetConfigUnlockedContent(
    appWidgetId: Int,
    repository: LitHubRepository,
    userPreferencesDataStore: UserPreferencesDataStore,
    darkTheme: Boolean,
    onClose: () -> Unit,
    onSave: (String?) -> Unit,
) {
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

    WidgetConfigScreen(
        selectedRepoFullName = selectedRepoFullName,
        pinnedRepos = pinnedRepos,
        allRepos = allRepos,
        displayRepos = displayRepos,
        isSaving = isSaving,
        initialPreviewDark = darkTheme,
        onSelectRepo = { selectedRepoFullName = it },
        onClose = onClose,
        onSave = { repoToSave ->
            if (!isSaving) {
                isSaving = true
                onSave(repoToSave)
            }
        },
    )
}

internal fun isOwnedAppWidgetId(
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    expectedProvider: ComponentName,
): Boolean {
    if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return false
    val activeIds = runCatching {
        appWidgetManager.getAppWidgetIds(expectedProvider)
    }.getOrNull()
    if (activeIds != null && appWidgetId in activeIds) {
        return true
    }
    val provider = runCatching {
        appWidgetManager.getAppWidgetInfo(appWidgetId)?.provider
    }.getOrNull()
    return provider == expectedProvider
}

internal fun applyPrivacyScreenFlag(window: Window, enabled: Boolean) {
    if (enabled) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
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
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors
    var manualInput by remember(selectedRepoFullName) {
        mutableStateOf(selectedRepoFullName.orEmpty())
    }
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
        previewHint = stringResource(R.string.widget_spotlight_config_preview_hint),
        onClose = onClose,
        onSave = { onSave(selectedRepoFullName) },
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
            isSelected = selectedRepoFullName.isNullOrBlank(),
            enabled = !isSaving,
            onClick = {
                if (!selectedRepoFullName.isNullOrBlank()) {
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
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
                                haptics.confirm()
                                onSelectRepo(normalized)
                            }
                        },
                    ),
                )
                Button(
                    onClick = {
                        val normalized = normalizedInput
                        if (normalized != null) {
                            haptics.confirm()
                            onSelectRepo(normalized)
                        }
                    },
                    enabled = isManualValid && !isSaving,
                    shape = LitHubControlShape,
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        disabledElevation = 0.dp,
                    ),
                    modifier = Modifier.height(52.dp),
                ) {
                    Text(
                        text = stringResource(R.string.widget_config_apply),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }
            if (manualInput.isNotBlank() && !isManualValid) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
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
                    val isSelected = selectedRepoFullName != null &&
                        selectedRepoFullName.equals(repo.fullName, ignoreCase = true)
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
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
        } else {
            Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "widgetRepoRowBg",
    )

    Row(
        modifier = Modifier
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
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    fontFamily = FontFamily.Monospace,
                ),
                color = if (isSelected) {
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
                        val dotColor = if (repo.languageColorHex != 0L) {
                            Color(repo.languageColorHex)
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                        Box(
                            modifier = Modifier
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

internal fun isValidOwnerRepo(input: String): Boolean =
    LitHubWidgetLogic.isValidOwnerRepo(input)
