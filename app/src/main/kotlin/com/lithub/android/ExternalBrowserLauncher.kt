package com.lithub.android

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri

private const val ANDROID_RESOLVER_PACKAGE = "android"
private const val PROBE_URL = "https://example.com"
private const val TOOLBAR_CORNER_RADIUS_DP = 16
private const val DEFAULT_SHEET_HEIGHT_RATIO = 0.78f
private const val DEFAULT_MIN_SHEET_HEIGHT_PX = 600
private const val SIGN_IN_SHEET_HEIGHT_RATIO = 0.82f
private const val SIGN_IN_MIN_SHEET_HEIGHT_PX = 640

internal data class CustomTabsSheetConfig(
    val heightRatio: Float = DEFAULT_SHEET_HEIGHT_RATIO,
    val minHeightPx: Int = DEFAULT_MIN_SHEET_HEIGHT_PX,
    val enableShareState: Boolean = true,
)

internal object ExternalBrowserLauncher {
    val DEFAULT_SHEET_CONFIG = CustomTabsSheetConfig()
    val SIGN_IN_SHEET_CONFIG =
        CustomTabsSheetConfig(
            heightRatio = SIGN_IN_SHEET_HEIGHT_RATIO,
            minHeightPx = SIGN_IN_MIN_SHEET_HEIGHT_PX,
            enableShareState = false,
        )

    fun resolveExternalBrowserPackage(
        context: Context,
        preferCustomTabs: Boolean,
    ): String? {
        val pm = context.packageManager
        val probeIntent =
            Intent(Intent.ACTION_VIEW, PROBE_URL.toUri())
                .addCategory(Intent.CATEGORY_BROWSABLE)
        val resolveInfos = queryBrowsableActivities(pm, probeIntent)
        val browserPackages =
            filterExternalBrowserPackages(
                candidatePackages = resolveInfos.map { it.activityInfo?.packageName },
                selfPackageName = context.packageName,
            )
        val customTabsPkg =
            if (preferCustomTabs && browserPackages.isNotEmpty()) {
                runCatching {
                    CustomTabsClient.getPackageName(context, browserPackages, false)
                }.getOrNull()
            } else {
                null
            }
        val defaultBrowser =
            if (browserPackages.isNotEmpty()) {
                resolveDefaultBrowserActivity(pm, probeIntent)?.activityInfo?.packageName
            } else {
                null
            }
        return selectExternalBrowserPackage(
            externalBrowserPackages = browserPackages,
            selfPackageName = context.packageName,
            customTabsPackage = customTabsPkg,
            defaultBrowserPackage = defaultBrowser,
        )
    }

    fun openUrl(
        context: Context,
        rawUrl: String,
        useCustomTabs: Boolean = true,
        requireExplicitHttpScheme: Boolean = false,
        sheetConfig: CustomTabsSheetConfig = DEFAULT_SHEET_CONFIG,
    ): Boolean {
        val trimmed = rawUrl.trim()
        if (!requireExplicitHttpScheme && isMailtoUrl(trimmed)) {
            return launchMailtoIntent(context, trimmed)
        }
        val normalized =
            normalizeLaunchUrl(
                rawUrl = trimmed,
                requireExplicitHttpScheme = requireExplicitHttpScheme,
            )
        val uri = normalized?.let { runCatching { it.toUri() }.getOrNull() }
        return when {
            uri == null -> false
            !useCustomTabs -> openInExternalBrowser(context, uri)
            else -> launchCustomTabsWithFallback(context, uri, sheetConfig)
        }
    }

    internal fun isMailtoUrl(rawUrl: String): Boolean = rawUrl.trim().startsWith("mailto:", ignoreCase = true)

    internal fun normalizeLaunchUrl(
        rawUrl: String,
        requireExplicitHttpScheme: Boolean = false,
    ): String? {
        val trimmed = rawUrl.trim()
        val hasHttpScheme =
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
        return when {
            trimmed.isEmpty() || trimmed.startsWith("#") -> null
            hasHttpScheme -> trimmed.takeIf { it.substringAfter("://").isNotBlank() }
            requireExplicitHttpScheme -> null
            !trimmed.contains("://") && !trimmed.contains(":") -> "https://$trimmed"
            else -> null
        }
    }

    internal fun filterExternalBrowserPackages(
        candidatePackages: Iterable<String?>,
        selfPackageName: String,
    ): List<String> =
        candidatePackages
            .mapNotNull { it?.takeIf(String::isNotBlank) }
            .filter { it != selfPackageName && it != ANDROID_RESOLVER_PACKAGE }
            .distinct()

    internal fun selectExternalBrowserPackage(
        externalBrowserPackages: List<String>,
        selfPackageName: String,
        customTabsPackage: String? = null,
        defaultBrowserPackage: String? = null,
    ): String? =
        when {
            externalBrowserPackages.isEmpty() -> null
            !customTabsPackage.isNullOrBlank() &&
                customTabsPackage != selfPackageName &&
                customTabsPackage != ANDROID_RESOLVER_PACKAGE -> customTabsPackage
            defaultBrowserPackage != null && defaultBrowserPackage in externalBrowserPackages -> defaultBrowserPackage
            else -> externalBrowserPackages.firstOrNull()
        }

    private fun launchMailtoIntent(
        context: Context,
        mailtoUrl: String,
    ): Boolean =
        runCatching {
            val emailIntent =
                Intent(Intent.ACTION_SENDTO, mailtoUrl.toUri())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(emailIntent)
        }.isSuccess

    private fun openInExternalBrowser(
        context: Context,
        uri: Uri,
    ): Boolean {
        val browserPkg = resolveExternalBrowserPackage(context, preferCustomTabs = false) ?: return false
        val viewIntent =
            Intent(Intent.ACTION_VIEW, uri)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .setPackage(browserPkg)
        return runCatching { context.startActivity(viewIntent) }.isSuccess
    }

    private fun launchCustomTabsWithFallback(
        context: Context,
        uri: Uri,
        sheetConfig: CustomTabsSheetConfig,
    ): Boolean {
        val customTabsPkg =
            resolveExternalBrowserPackage(context, preferCustomTabs = true)
                ?: return openInExternalBrowser(context, uri)
        val sheetHeightPx =
            (context.resources.displayMetrics.heightPixels * sheetConfig.heightRatio)
                .toInt()
                .coerceAtLeast(sheetConfig.minHeightPx)
        val launched =
            runCatching {
                val builder =
                    CustomTabsIntent
                        .Builder()
                        .setShowTitle(true)
                        .setUrlBarHidingEnabled(true)
                        .setColorScheme(CustomTabsIntent.COLOR_SCHEME_SYSTEM)
                        .setToolbarCornerRadiusDp(TOOLBAR_CORNER_RADIUS_DP)
                        .setInitialActivityHeightPx(sheetHeightPx, CustomTabsIntent.ACTIVITY_HEIGHT_ADJUSTABLE)
                if (sheetConfig.enableShareState) {
                    builder.setShareState(CustomTabsIntent.SHARE_STATE_ON)
                }
                val customTabsIntent = builder.build()
                customTabsIntent.intent.setPackage(customTabsPkg)
                customTabsIntent.launchUrl(context, uri)
                true
            }.getOrDefault(false)
        return launched || openInExternalBrowser(context, uri)
    }
}

private fun queryBrowsableActivities(
    pm: PackageManager,
    probeIntent: Intent,
): List<ResolveInfo> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(
            probeIntent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()),
        )
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(probeIntent, PackageManager.MATCH_ALL)
    }

private fun resolveDefaultBrowserActivity(
    pm: PackageManager,
    probeIntent: Intent,
): ResolveInfo? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.resolveActivity(
            probeIntent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
        )
    } else {
        @Suppress("DEPRECATION")
        pm.resolveActivity(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
    }
