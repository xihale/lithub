package com.lithub.android.profile.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.designsystem.component.SvgAdaptationMode
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.svgDarkModeAdaptation
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalPureBlackDarkMode
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ZenModeConfig

/**
 * Rich realistic Kotlin snippet exercising annotations, comments, generics, suspend/Flow,
 * lambdas, string templates, numbers, and a deliberately long line to make word-wrap
 * toggling immediately visible in Reading settings.
 */
internal val SETTINGS_CODE_PREVIEW_SAMPLE: String =
    """
    // Live syntax & layout preview
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun <T : ReviewItem> syncPullRequests(
        repo: String,
        limit: Int = 25,
    ): Flow<List<T>> = fetchStream(repo).map { items ->
        val summary =
            "Synced ${'$'}{items.size}/${'$'}limit items for ${'$'}repo (etag=W/\"a7f3c9\", retries=0)"
        items.filter { it.isOpen && !it.isDraft }
            .sortedByDescending { it.updatedAtEpochMs }
            .also { logger.debug(summary) }
    }
    """.trimIndent()

/**
 * Embedded sample SVGs rendered through Coil + [DarkModeSvgDecoder] so users see
 * the exact effect of AUTO / SMART_INVERT / OFF in real time.
 */
internal object SettingsSvgPreviewSamples {
    /** Forced-light diagram with #ffffff canvas, #f6f8fa boxes, #24292f ink, and brand blue. */
    val forcedLightDiagramSvg: ByteArray =
        """
        <svg xmlns="http://www.w3.org/2000/svg" width="160" height="72" viewBox="0 0 160 72">
          <rect width="160" height="72" fill="#ffffff"/>
          <rect x="8" y="18" width="54" height="36" rx="6" fill="#f6f8fa" stroke="#d0d7de" stroke-width="1.5"/>
          <text x="35" y="40" text-anchor="middle" font-family="sans-serif" font-size="11" fill="#24292f">Client</text>
          <line x1="64" y1="36" x2="92" y2="36" stroke="#24292f" stroke-width="1.8"/>
          <polygon points="90,32 97,36 90,40" fill="#24292f"/>
          <rect x="98" y="18" width="54" height="36" rx="6" fill="#0969da"/>
          <text x="125" y="40" text-anchor="middle" font-family="sans-serif" font-size="11" fill="#ffffff">API</text>
        </svg>
        """.trimIndent().encodeToByteArray()

    /** Monochrome dark-ink icon on transparent background (becomes invisible in dark mode if OFF). */
    val monochromeIconSvg: ByteArray =
        """
        <svg xmlns="http://www.w3.org/2000/svg" width="72" height="72" viewBox="0 0 24 24">
          <circle cx="6" cy="6" r="2.2" fill="none" stroke="#000000" stroke-width="1.8"/>
          <circle cx="18" cy="6" r="2.2" fill="none" stroke="#000000" stroke-width="1.8"/>
          <circle cx="6" cy="18" r="2.2" fill="none" stroke="#000000" stroke-width="1.8"/>
          <path d="M6 8.2V15.8M18 8.2C18 12.2 14 12.2 6 12.2"
                fill="none" stroke="#000000" stroke-width="1.8" stroke-linecap="round"/>
        </svg>
        """.trimIndent().encodeToByteArray()

    /** Shields.io-style colorful badge that AUTO preserves untouched. */
    val shieldsBadgeSvg: ByteArray =
        """
        <svg xmlns="http://www.w3.org/2000/svg" width="108" height="24" viewBox="0 0 108 24">
          <rect width="46" height="24" rx="4" fill="#555555"/>
          <rect x="42" width="66" height="24" rx="4" fill="#2da44e"/>
          <rect x="42" width="6" height="24" fill="#2da44e"/>
          <text x="23" y="16" text-anchor="middle" font-family="sans-serif" font-size="11" fill="#ffffff">build</text>
          <text x="76" y="16" text-anchor="middle" font-family="sans-serif"
                font-size="11" font-weight="bold" fill="#ffffff">passing</text>
        </svg>
        """.trimIndent().encodeToByteArray()
}

/**
 * Interactive live SVG preview card rendering embedded SVG samples through Coil's
 * [DarkModeSvgDecoder] with the user's selected [SvgAdaptationMode].
 */
@Composable
fun SettingsSvgAdaptationPreviewCard(
    svgModeKey: String,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val pureBlack = LocalPureBlackDarkMode.current
    val haptics = rememberLitHubHaptics()
    val mode = remember(svgModeKey) { SvgAdaptationMode.fromStorageValue(svgModeKey) }

    // Default to dark preview when in dark mode, or allow toggling Dark/Light surface
    // so users in Light theme can still inspect dark-mode SVG adaptation live.
    var previewDark by remember { mutableStateOf(true) }
    LaunchedEffect(extended.isDark) {
        if (extended.isDark) {
            previewDark = true
        }
    }

    val canvasBg =
        when {
            previewDark && pureBlack -> Color.Black
            previewDark -> Color(0xFF0D1117)
            else -> Color(0xFFFFFFFF)
        }
    val canvasBorder = if (previewDark) Color(0xFF30363D) else Color(0xFFD0D7DE)
    val tileLabelColor = if (previewDark) Color(0xFF9198A1) else Color(0xFF57606A)

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Live diagram preview",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        if (!extended.isDark && previewDark) {
                            "Simulated dark surface · applies in Dark / Pure Black theme"
                        } else if (previewDark) {
                            "Mode: ${SettingsFormatters.svgAdaptationLabel(svgModeKey)} on dark surface"
                        } else {
                            "Light surface · Diagrams show as authored"
                        },
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(0.dp),
                color = extended.segmentedTrack,
                border = BorderStroke(0.5.dp, extended.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    PreviewSurfaceChip(
                        label = "Dark",
                        selected = previewDark,
                        onClick = {
                            if (!previewDark) {
                                haptics.segmentTick()
                                previewDark = true
                            }
                        },
                    )
                    PreviewSurfaceChip(
                        label = "Light",
                        selected = !previewDark,
                        onClick = {
                            if (previewDark) {
                                haptics.segmentTick()
                                previewDark = false
                            }
                        },
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(0.dp),
            color = canvasBg,
            border = BorderStroke(0.75.dp, canvasBorder),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SvgPreviewTile(
                    id = "diagram",
                    label = "Bright Diagram",
                    svgBytes = SettingsSvgPreviewSamples.forcedLightDiagramSvg,
                    previewDark = previewDark,
                    mode = mode,
                    labelColor = tileLabelColor,
                    imageHeight = 88.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    SvgPreviewTile(
                        id = "mono",
                        label = "Mono Icon",
                        svgBytes = SettingsSvgPreviewSamples.monochromeIconSvg,
                        previewDark = previewDark,
                        mode = mode,
                        labelColor = tileLabelColor,
                        imageHeight = 36.dp,
                        modifier = Modifier.weight(1f),
                    )
                    SvgPreviewTile(
                        id = "badge",
                        label = "Colorful Badge",
                        svgBytes = SettingsSvgPreviewSamples.shieldsBadgeSvg,
                        previewDark = previewDark,
                        mode = mode,
                        labelColor = tileLabelColor,
                        imageHeight = 26.dp,
                        modifier = Modifier.weight(1.3f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PreviewSurfaceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier =
            Modifier
                .clip(RoundedCornerShape(0.dp))
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(0.dp),
        color = if (selected) extended.segmentedActive else Color.Transparent,
        border = if (selected) BorderStroke(0.5.dp, extended.hairline) else null,
    ) {
        Text(
            text = label,
            style =
                MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
            color =
                if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SvgPreviewTile(
    id: String,
    label: String,
    svgBytes: ByteArray,
    previewDark: Boolean,
    mode: SvgAdaptationMode,
    labelColor: Color,
    imageHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val request =
        remember(id, previewDark, mode) {
            ImageRequest
                .Builder(context)
                .data(svgBytes)
                .memoryCacheKey("settings_svg_preview_${id}_${previewDark}_${mode.storageValue}")
                .svgDarkModeAdaptation(isDarkTheme = previewDark, mode = mode)
                .build()
        }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(imageHeight + 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = request,
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(imageHeight),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Rich live syntax-highlighted code preview card backed by [LitHubSyntaxHighlighter].
 * Reacts immediately to [codeTheme], [codeFontSizeSp], [wordWrap], and current dark/light theme.
 */
@Composable
fun SettingsCodePreviewCard(
    codeTheme: CodeTheme,
    codeFontSizeSp: Int,
    wordWrap: Boolean,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val clampedFontSize = codeFontSizeSp.coerceIn(11, 18)
    val lineHeightSp = (clampedFontSize + 5).sp
    val highlightedLines =
        remember(codeTheme, extended.isDark) {
            LitHubSyntaxHighlighter.highlightLines(
                code = SETTINGS_CODE_PREVIEW_SAMPLE,
                language = "kotlin",
                isDark = extended.isDark,
                codeTheme = codeTheme,
            )
        }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(0.dp),
            color = extended.codeWell,
            border = BorderStroke(0.5.dp, extended.hairline),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(extended.segmentedTrack.copy(alpha = 0.6f))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "PullRequestSync.kt",
                        style =
                            MaterialTheme.typography.labelMedium.copy(
                                fontFamily = LitHubMonoFamily,
                                fontWeight = FontWeight.Medium,
                            ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            "${codeTheme.label} · ${SettingsFormatters.codeFontSizeLabel(clampedFontSize)} · " +
                                "${if (wordWrap) "Wrap" else "Scroll"}",
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }

                LitHubHairlineDivider()

                val scrollState = rememberScrollState()
                val codeBlockModifier =
                    if (wordWrap) {
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(scrollState)
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    }

                Column(
                    modifier = codeBlockModifier,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    highlightedLines.forEachIndexed { index, annotatedLine ->
                        Row(
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = "${index + 1}",
                                fontFamily = LitHubMonoFamily,
                                fontSize = (clampedFontSize - 1).coerceAtLeast(10).sp,
                                lineHeight = lineHeightSp,
                                color = extended.textTertiary.copy(alpha = 0.65f),
                                modifier = Modifier.widthIn(min = 20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = annotatedLine,
                                fontFamily = LitHubMonoFamily,
                                fontSize = clampedFontSize.sp,
                                lineHeight = lineHeightSp,
                                softWrap = wordWrap,
                                maxLines = if (wordWrap) Int.MAX_VALUE else 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive Things 3 live preview card illustrating the active [ZenModeConfig]
 * across a miniature Repo row, Inbox indicator, and Focus/Reading strip.
 */
@Composable
fun ZenModePreviewCard(
    config: ZenModeConfig,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val scheme = MaterialTheme.colorScheme

    val badgeColorSpec = LitHubMotion.colorSpec()
    val badgeContainer by animateColorAsState(
        targetValue = if (config.enabled) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = badgeColorSpec,
        label = "zenPreviewBadgeContainer",
    )
    val badgeContent by animateColorAsState(
        targetValue = if (config.enabled) scheme.primary else scheme.onSurfaceVariant,
        animationSpec = badgeColorSpec,
        label = "zenPreviewBadgeContent",
    )

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        shape = LitHubCardShape,
        color = extended.cardSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header row: "Live preview" + status pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Live preview",
                    style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.Medium),
                    color = extended.textTertiary,
                    maxLines = 1,
                )
                Surface(
                    shape = RoundedCornerShape(0.dp),
                    color = badgeContainer,
                ) {
                    Text(
                        text = if (config.enabled) "Zen active" else "Standard",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeContent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        maxLines = 1,
                    )
                }
            }

            // Row A: Miniature Repo row
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (config.isMinimalistUiActive) 3.dp else 5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "lithub/android",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Kotlin · 2h",
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
                Text(
                    text =
                        "A calm, keyboard-friendly Android client for GitHub code review, triage, and focused " +
                            "reading.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = if (config.isMinimalistUiActive) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                AnimatedVisibility(
                    visible = !config.isMinimalistUiActive,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ZenPreviewTag(
                            text = "android",
                            containerColor = extended.emeraldContainer,
                            contentColor = extended.emerald,
                        )
                        ZenPreviewTag(
                            text = "compose",
                            containerColor = extended.purpleContainer,
                            contentColor = extended.purple,
                        )
                    }
                }
                AnimatedVisibility(
                    visible = !config.isHideSocialMetricsActive,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.StarOutline,
                                contentDescription = null,
                                tint = extended.textTertiary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "1.4k",
                                style = LitHubMetaTextStyle.tabularNumbers(),
                                color = extended.textTertiary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.CallSplit,
                                contentDescription = null,
                                tint = extended.textTertiary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "128",
                                style = LitHubMetaTextStyle.tabularNumbers(),
                                color = extended.textTertiary,
                            )
                        }
                    }
                }
            }

            // Row B: Miniature Inbox indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Inbox,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Inbox",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                    )
                }
                if (config.isHideSocialMetricsActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary),
                        )
                        Text(
                            text = "New items",
                            style = LitHubMetaTextStyle,
                            color = extended.textTertiary,
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(percent = 50),
                            color = extended.coral,
                        ) {
                            Text(
                                text = "12",
                                style =
                                    MaterialTheme.typography.labelSmall.tabularNumbers().copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                color = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                        Text(
                            text = "12 unread",
                            style = LitHubMetaTextStyle.tabularNumbers(),
                            color = extended.textTertiary,
                        )
                    }
                }
            }

            // Row C: Concise live tags for Focus Filtering / Immersive Reading
            AnimatedVisibility(
                visible = config.isFocusFilteringActive || config.isImmersiveReadingActive,
                enter = LitHubMotion.expandEnter(),
                exit = LitHubMotion.collapseExit(),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (config.isFocusFilteringActive) {
                        ZenPreviewTag(
                            text = "Direct items first",
                            containerColor = scheme.surfaceContainerHigh,
                            contentColor = scheme.onSurfaceVariant,
                        )
                    }
                    if (config.isImmersiveReadingActive) {
                        ZenPreviewTag(
                            text = "Auto-hide reading chrome",
                            containerColor = scheme.surfaceContainerHigh,
                            contentColor = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZenPreviewTag(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = containerColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            maxLines = 1,
        )
    }
}
