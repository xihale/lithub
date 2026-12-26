package com.lithub.android.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.lithub.android.R
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.ThemeContrast
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.profile.settings.SettingsSegmentedRow
import com.lithub.android.rememberSystemAnimatorScaleZero
import com.lithub.android.resolveEffectiveReducedMotion
import com.lithub.android.security.AppLockManager
import com.lithub.android.security.AppLockOverlay
import com.lithub.android.security.AppLockState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Validates `EXTRA_APPWIDGET_ID` ownership against [expectedProvider], attaches [appLockManager],
 * enforces `FLAG_SECURE` when privacy screen is enabled, enables edge-to-edge rendering, collects
 * `LitHubTheme` preference flows, and invokes [content] only when [appLockManager] is unlocked.
 */
internal fun AppCompatActivity.setWidgetConfigContent(
    userPreferencesDataStore: UserPreferencesDataStore,
    appLockManager: AppLockManager,
    expectedProvider: ComponentName,
    content: @Composable (appWidgetId: Int, darkTheme: Boolean) -> Unit,
) {
    setResult(Activity.RESULT_CANCELED)

    val appWidgetId =
        intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

    if (!isOwnedAppWidgetId(AppWidgetManager.getInstance(this), appWidgetId, expectedProvider)) {
        finish()
        return
    }

    appLockManager.attachToProcessLifecycle()
    lifecycleScope.launch {
        userPreferencesDataStore.privacyScreenEnabled
            .distinctUntilChanged()
            .collect { enabled ->
                applyPrivacyScreenFlag(window, enabled)
            }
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
        val reducedMotionEnabled by userPreferencesDataStore.reducedMotionEnabled
            .collectAsStateWithLifecycle(initialValue = false)
        val systemAnimatorScaleZero = rememberSystemAnimatorScaleZero()
        val effectiveReducedMotion =
            resolveEffectiveReducedMotion(
                inAppReducedMotion = reducedMotionEnabled,
                systemAnimatorScaleZero = systemAnimatorScaleZero,
            )
        val hapticFeedbackEnabled by userPreferencesDataStore.hapticFeedbackEnabled
            .collectAsStateWithLifecycle(initialValue = true)
        val lockState by appLockManager.lockState.collectAsStateWithLifecycle()

        val darkTheme =
            when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

        LitHubTheme(
            darkTheme = darkTheme,
            dynamicColor = dynamicColor,
            pureBlackDarkMode = pureBlackDarkMode,
            themeContrast = ThemeContrast.fromStorageValue(themeContrast),
            reducedMotion = effectiveReducedMotion,
            hapticFeedbackEnabled = hapticFeedbackEnabled,
        ) {
            when (lockState) {
                AppLockState.Loading -> {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {}
                }

                AppLockState.Locked -> {
                    AppLockOverlay(
                        activity = this@setWidgetConfigContent,
                        onUnlocked = { appLockManager.unlock() },
                    )
                }

                AppLockState.Unlocked -> {
                    content(appWidgetId, darkTheme)
                }
            }
        }
    }
}

internal fun isOwnedAppWidgetId(
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    expectedProvider: ComponentName,
): Boolean {
    if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return false
    val activeIds =
        runCatching {
            appWidgetManager.getAppWidgetIds(expectedProvider)
        }.getOrNull()
    if (activeIds != null && appWidgetId in activeIds) {
        return true
    }
    val provider =
        runCatching {
            appWidgetManager.getAppWidgetInfo(appWidgetId)?.provider
        }.getOrNull()
    return provider == expectedProvider
}

internal fun applyPrivacyScreenFlag(
    window: Window,
    enabled: Boolean,
) {
    if (enabled) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

/**
 * Shared flat, edge-to-edge editorial scaffold for Glance widget configuration activities,
 * aligned with LitHub's Crisp Paper × Linear Obsidian design system.
 */
@Composable
internal fun WidgetConfigScaffold(
    title: String,
    saveLabel: String,
    isSaving: Boolean,
    saveEnabled: Boolean = true,
    initialPreviewDark: Boolean = isSystemInDarkTheme(),
    previewHint: String? = null,
    onClose: () -> Unit,
    onSave: () -> Unit,
    previewContent: @Composable (previewDark: Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val haptics = rememberLitHubHaptics()
    val extended = LitHubTheme.extendedColors
    var previewDark by remember(initialPreviewDark) { mutableStateOf(initialPreviewDark) }
    val scrollState = rememberScrollState()
    val colorSpec = LitHubMotion.colorSpec()
    val previewBackdropColor by animateColorAsState(
        targetValue = if (previewDark) Color(0xFF0E1117) else Color(0xFFEDF2F7),
        animationSpec = colorSpec,
        label = "widgetConfigPreviewBackdrop",
    )
    val glowColor by animateColorAsState(
        targetValue =
            if (previewDark) {
                Color(0xFF58A6FF).copy(alpha = 0.10f)
            } else {
                Color(0xFF2574E8).copy(alpha = 0.09f)
            },
        animationSpec = colorSpec,
        label = "widgetConfigPreviewGlow",
    )
    val dotColor by animateColorAsState(
        targetValue =
            if (previewDark) {
                Color.White.copy(alpha = 0.07f)
            } else {
                Color(0xFF0F172A).copy(alpha = 0.08f)
            },
        animationSpec = colorSpec,
        label = "widgetConfigPreviewDots",
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LitHubTopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose, enabled = !isSaving) {
                        Icon(
                            imageVector = LitHubIcons.Close,
                            contentDescription = stringResource(R.string.widget_config_close),
                        )
                    }
                },
                actions = {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier =
                                Modifier
                                    .padding(end = 16.dp)
                                    .size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 0.dp,
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = extended.hairline,
                    )
                    Button(
                        onClick = {
                            haptics.confirm()
                            onSave()
                        },
                        enabled = saveEnabled && !isSaving,
                        shape = LitHubControlShape,
                        elevation =
                            ButtonDefaults.buttonElevation(
                                defaultElevation = 0.dp,
                                pressedElevation = 0.dp,
                                disabledElevation = 0.dp,
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .height(48.dp),
                    ) {
                        Text(
                            text = saveLabel,
                            style =
                                MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState),
        ) {
            // Editorial preview header with unified segmented Light/Dark switch
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.widget_config_preview),
                    style =
                        MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp,
                        ),
                    color = extended.textTertiary,
                    modifier = Modifier.weight(1f),
                )
                SettingsSegmentedRow(
                    options =
                        listOf(
                            false to stringResource(R.string.widget_config_preview_light),
                            true to stringResource(R.string.widget_config_preview_dark),
                        ),
                    selected = previewDark,
                    onSelect = { dark ->
                        if (previewDark != dark) {
                            haptics.segmentTick()
                            previewDark = dark
                        }
                    },
                    modifier = Modifier.width(136.dp),
                )
            }

            // Full-width dot-grid atmospheric preview stage bounded by whisper-quiet hairlines
            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(previewBackdropColor)
                        .drawBehind {
                            val center = Offset(size.width * 0.5f, size.height * 0.36f)
                            val radius = maxOf(size.width, size.height) * 0.65f
                            drawRect(
                                brush =
                                    Brush.radialGradient(
                                        colors = listOf(glowColor, Color.Transparent),
                                        center = center,
                                        radius = radius,
                                    ),
                            )
                            val step = 16.dp.toPx()
                            val dotRadius = 0.9.dp.toPx()
                            var y = step / 2f
                            while (y < size.height) {
                                var x = step / 2f
                                while (x < size.width) {
                                    drawCircle(
                                        color = dotColor,
                                        radius = dotRadius,
                                        center = Offset(x, y),
                                    )
                                    x += step
                                }
                                y += step
                            }
                        }.padding(horizontal = 20.dp, vertical = 26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier.shadow(
                            elevation = if (previewDark) 8.dp else 12.dp,
                            shape = RoundedCornerShape(24.dp),
                            ambientColor = Color.Black.copy(alpha = if (previewDark) 0.45f else 0.14f),
                            spotColor = Color.Black.copy(alpha = if (previewDark) 0.5f else 0.16f),
                        ),
                ) {
                    previewContent(previewDark)
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)

            if (!previewHint.isNullOrBlank()) {
                Text(
                    text = previewHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            content()

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
internal fun WidgetConfigSectionLabel(
    text: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style =
                MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                ),
            color = extended.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!trailing.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailing,
                style =
                    MaterialTheme.typography.labelSmall
                        .copy(fontWeight = FontWeight.SemiBold)
                        .tabularNumbers(),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun WidgetConfigHairline(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(start = 16.dp),
        thickness = 0.5.dp,
        color = LitHubTheme.extendedColors.hairline,
    )
}

@Composable
internal fun WidgetConfigEdgeHairline(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = LitHubTheme.extendedColors.hairline,
    )
}

@Composable
internal fun WidgetConfigOptionRow(
    title: String,
    subtitle: String? = null,
    isSelected: Boolean,
    enabled: Boolean = true,
    showTrailingCheck: Boolean = true,
    titleFontFamily: FontFamily? = null,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val containerColor by animateColorAsState(
        targetValue =
            if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
            } else {
                Color.Transparent
            },
        animationSpec = LitHubMotion.colorSpec(),
        label = "widgetConfigRowBg",
    )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(containerColor)
                .clickable(enabled = enabled, onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style =
                    MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        fontFamily = titleFontFamily ?: MaterialTheme.typography.titleSmall.fontFamily,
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
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showTrailingCheck && isSelected) {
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

/**
 * Flat `0dp` segmented control aligned with [SettingsSegmentedRow], with optional disabled items.
 */
@Composable
internal fun <T> WidgetConfigSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    disabledValues: Set<T> = emptySet(),
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(LitHubControlShape)
                .background(extended.segmentedTrack)
                .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = selected == value
            val isOptionEnabled = enabled && value !in disabledValues
            val segmentColorSpec = LitHubMotion.colorSpec()
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) extended.segmentedActive else Color.Transparent,
                animationSpec = segmentColorSpec,
                label = "widgetSegmentBg_$label",
            )
            val textColor by animateColorAsState(
                targetValue =
                    when {
                        isSelected -> MaterialTheme.colorScheme.onSurface
                        !isOptionEnabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                animationSpec = segmentColorSpec,
                label = "widgetSegmentText_$label",
            )
            LitHubTouchTarget(
                onClick = { onSelect(value) },
                enabled = isOptionEnabled,
                role = Role.Tab,
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                    shape = LitHubControlShape,
                    color = bgColor,
                    border = if (isSelected) BorderStroke(0.5.dp, extended.hairline) else null,
                    shadowElevation = 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style =
                                MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
