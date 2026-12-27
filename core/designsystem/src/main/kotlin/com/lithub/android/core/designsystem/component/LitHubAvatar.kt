package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lithub.android.core.designsystem.theme.LitHubSansFamily
import com.lithub.android.core.designsystem.theme.LitHubTheme

private val LightMonogramPalette =
    listOf(
        Color(0xFFE6F0FD) to Color(0xFF1A56B8),
        Color(0xFFE6F6EE) to Color(0xFF157347),
        Color(0xFFF2ECFC) to Color(0xFF6342A8),
        Color(0xFFFEF5E4) to Color(0xFFA86400),
        Color(0xFFFDECEE) to Color(0xFFB8323B),
        Color(0xFFE4F4F7) to Color(0xFF0E6D82),
    )

private val DarkMonogramPalette =
    listOf(
        Color(0xFF1A2F4B) to Color(0xFF79B8FF),
        Color(0xFF132E21) to Color(0xFF56D364),
        Color(0xFF281E3E) to Color(0xFFB892FF),
        Color(0xFF332610) to Color(0xFFE3B341),
        Color(0xFF3A1A1E) to Color(0xFFFF7B72),
        Color(0xFF132D35) to Color(0xFF56D4DD),
    )

private val GitHubLoginRegex = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?$")

private fun resolveAvatarUrl(
    avatarUrl: String?,
    fallbackName: String,
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String? {
    val explicit = avatarUrl?.trim()
    if (!explicit.isNullOrEmpty()) return explicit
    val login = fallbackName.trim()
    return if (login.isNotEmpty() && GitHubLoginRegex.matches(login)) {
        val base =
            com.lithub.android.core.model.GitHubUrlBuilder
                .normalizeWebBaseUrl(webBaseUrl)
        "$base/$login.png?size=128"
    } else {
        null
    }
}

/**
 * Circular user/organization avatar powered by Coil 3 with exact pixel sizing,
 * automatic GitHub avatar resolution when [avatarUrl] is missing, and
 * deterministic tonal monogram fallback.
 */
@Composable
fun LitHubAvatar(
    avatarUrl: String?,
    fallbackName: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val webBaseUrl = com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl.current
    val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
    val resolvedUrl =
        remember(avatarUrl, fallbackName, webBaseUrl) {
            resolveAvatarUrl(avatarUrl, fallbackName, webBaseUrl)
        }

    val palette = if (extended.isDark) DarkMonogramPalette else LightMonogramPalette
    val (bgColor, fgColor) =
        remember(fallbackName, extended.isDark) {
            val index = Math.floorMod(fallbackName.trim().lowercase().hashCode(), palette.size)
            palette[index]
        }
    val initial =
        remember(fallbackName) {
            fallbackName
                .trim()
                .firstOrNull { it.isLetterOrDigit() }
                ?.uppercaseChar()
                ?.toString() ?: "?"
        }
    val fontSize =
        remember(size) {
            (size.value * 0.42f).coerceIn(10f, 32f).sp
        }

    var imageLoaded by remember(resolvedUrl) { mutableStateOf(false) }

    val avatarContent: @Composable (Modifier) -> Unit = { visualModifier ->
        Box(
            modifier =
                visualModifier
                    .size(size)
                    .clip(CircleShape)
                    .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            if (!imageLoaded) {
                Text(
                    text = initial,
                    style =
                        TextStyle(
                            color = fgColor,
                            fontFamily = LitHubSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = fontSize,
                            lineHeight = fontSize,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle =
                                LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both,
                                ),
                        ),
                    maxLines = 1,
                )
            }

            if (resolvedUrl != null) {
                val request =
                    remember(resolvedUrl, sizePx, context) {
                        ImageRequest
                            .Builder(context)
                            .data(resolvedUrl)
                            .size(sizePx, sizePx)
                            .crossfade(150)
                            .build()
                    }
                AsyncImage(
                    model = request,
                    contentDescription = fallbackName,
                    contentScale = ContentScale.Crop,
                    onSuccess = { imageLoaded = true },
                    onError = { imageLoaded = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (onClick != null) {
        Box(
            modifier =
                modifier
                    .sizeIn(
                        minWidth = LitHubMinTouchTargetSize,
                        minHeight = LitHubMinTouchTargetSize,
                    ).clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClick = onClick,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            avatarContent(Modifier)
        }
    } else {
        avatarContent(modifier)
    }
}
