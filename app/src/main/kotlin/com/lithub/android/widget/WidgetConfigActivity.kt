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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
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

            var currentConfiguredRepo by remember { mutableStateOf<String?>(null) }
            var isSaving by remember { mutableStateOf(false) }

            LaunchedEffect(appWidgetId) {
                currentConfiguredRepo = runCatching {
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
                    currentConfiguredRepo = currentConfiguredRepo,
                    repos = displayRepos,
                    isSaving = isSaving,
                    onClose = { finish() },
                    onSelectRepo = { selectedRepoFullName ->
                        if (!isSaving) {
                            isSaving = true
                            saveSelectionAndFinish(
                                appWidgetId = appWidgetId,
                                selectedRepoFullName = selectedRepoFullName,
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
                userPreferencesDataStore.setWidgetRepo(appWidgetId, selectedRepoFullName)
                LitHubWidgetUpdater.updateAll(this@WidgetConfigActivity)
            }
            val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(Activity.RESULT_OK, resultValue)
            finish()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetConfigScreen(
    currentConfiguredRepo: String?,
    repos: List<RepoSummary>,
    isSaving: Boolean,
    onClose: () -> Unit,
    onSelectRepo: (String?) -> Unit,
) {
    var manualInput by remember(currentConfiguredRepo) {
        mutableStateOf(currentConfiguredRepo.orEmpty())
    }
    val extended = LitHubTheme.extendedColors
    val trimmedInput = manualInput.trim()
    val isManualValid = remember(trimmedInput) { isValidOwnerRepo(trimmedInput) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LitHubTopAppBar(
                title = {
                    Text(
                        text = "Configure Spotlight Widget",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose, enabled = !isSaving) {
                        Icon(
                            imageVector = LitHubIcons.Close,
                            contentDescription = "Close",
                        )
                    }
                },
                actions = {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 16.dp)
                                .size(20.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "auto_default") {
                val isSelected = currentConfiguredRepo.isNullOrBlank()
                ConfigOptionCard(
                    title = "Auto / Default",
                    subtitle = "Cycle through pinned and top repositories automatically",
                    isSelected = isSelected,
                    enabled = !isSaving,
                    onClick = { onSelectRepo(null) },
                )
            }

            item(key = "manual_input") {
                Surface(
                    shape = LitHubCardShape,
                    color = extended.cardSurface,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, extended.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Custom Repository",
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
                                placeholder = { Text("owner/repo") },
                                isError = trimmedInput.isNotEmpty() && !isManualValid,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (isManualValid && !isSaving) {
                                            onSelectRepo(trimmedInput)
                                        }
                                    },
                                ),
                            )
                            Button(
                                onClick = { onSelectRepo(trimmedInput) },
                                enabled = isManualValid && !isSaving,
                            ) {
                                Text("Apply")
                            }
                        }
                        if (trimmedInput.isNotEmpty() && !isManualValid) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Use owner/repo format (e.g. torvalds/linux)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            if (repos.isNotEmpty()) {
                item(key = "repos_header") {
                    Text(
                        text = "Pinned & Cached Repositories",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp),
                    )
                }

                items(
                    items = repos,
                    key = { it.fullName },
                    contentType = { "widget_repo_option" },
                ) { repo ->
                    val isSelected = currentConfiguredRepo != null &&
                        currentConfiguredRepo.equals(repo.fullName, ignoreCase = true)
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
private fun ConfigOptionCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        extended.cardSurface
    }
    Surface(
        shape = LitHubCardShape,
        color = containerColor,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, extended.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(LitHubCardShape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isSelected) {
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                    imageVector = LitHubIcons.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                )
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
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        extended.cardSurface
    }
    Surface(
        shape = LitHubCardShape,
        color = containerColor,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, extended.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(LitHubCardShape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = repo.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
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
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                    imageVector = LitHubIcons.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

internal fun isValidOwnerRepo(input: String): Boolean {
    val parts = input.split('/')
    if (parts.size != 2) return false
    val owner = parts[0]
    val name = parts[1]
    return owner.isNotBlank() &&
        name.isNotBlank() &&
        !owner.any { it.isWhitespace() } &&
        !name.any { it.isWhitespace() }
}
