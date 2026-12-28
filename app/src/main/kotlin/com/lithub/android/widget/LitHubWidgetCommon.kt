package com.lithub.android.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.lithub.android.MainActivity
import com.lithub.android.R
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.ContributionCalendarCacheEntry
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.unit.ColorProvider as FixedColorProvider

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface LitHubWidgetEntryPoint {
    fun repository(): LitHubRepository

    fun preferences(): UserPreferencesDataStore
}

data class WidgetRefreshResult(
    val succeeded: Int,
    val failed: Int,
) {
    val total: Int
        get() = succeeded + failed
    val isFullSuccess: Boolean
        get() = failed == 0
    val isPartialFailure: Boolean
        get() = succeeded > 0 && failed > 0
}

object LitHubWidgetUpdater {
    suspend fun updateAll(
        context: Context,
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): WidgetRefreshResult {
        val appContext = context.applicationContext
        return updateAllWidgetsConcurrently(
            updaters =
                listOf(
                    { LitHubSummaryWidget().updateAll(appContext) },
                    { ContributionHeatmapWidget().updateAll(appContext) },
                    { ContributionStreakWidget().updateAll(appContext) },
                    { RepoSpotlightWidget().updateAll(appContext) },
                    { TrackedItemsWidget().updateAll(appContext) },
                ),
            dispatcher = dispatcher,
        )
    }

    internal suspend fun updateAllWidgetsConcurrently(
        updaters: List<suspend () -> Unit>,
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): WidgetRefreshResult =
        withContext(dispatcher) {
            coroutineScope {
                val outcomes =
                    updaters
                        .map { updater ->
                            async {
                                try {
                                    updater()
                                    true
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (_: Throwable) {
                                    false
                                }
                            }
                        }.awaitAll()
                val succeeded = outcomes.count { it }
                WidgetRefreshResult(
                    succeeded = succeeded,
                    failed = outcomes.size - succeeded,
                )
            }
        }
}

internal suspend fun resolveWidgetAccountKey(
    preferences: UserPreferencesDataStore,
    login: String,
): String {
    preferences.activeAccountKey.value
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.let { return it }
    runCatching { preferences.getAccessToken() }.fold(onSuccess = {}, onFailure = {})
    preferences.activeAccountKey.value
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.let { return it }
    return StoredAccount.buildAccountKey(preferences.host, login)
}

internal data class WidgetBootstrapContext(
    val appContext: Context,
    val repository: LitHubRepository,
    val preferences: UserPreferencesDataStore,
    val userLogin: String,
    val themeMode: ThemeMode,
    val webBaseUrl: String,
)

internal suspend fun <T> loadWidgetSnapshot(
    context: Context,
    onSignedOut: (themeMode: ThemeMode, webBaseUrl: String) -> T,
    onError: (isSignedIn: Boolean, themeMode: ThemeMode) -> T,
    load: suspend (WidgetBootstrapContext) -> T,
): T {
    val appContext = context.applicationContext
    var entryPoint: LitHubWidgetEntryPoint? = null
    return loadWidgetSnapshot(
        awaitPreload = {
            EntryPointAccessors
                .fromApplication(appContext, LitHubWidgetEntryPoint::class.java)
                .also { entryPoint = it }
                .preferences()
                .awaitPreload()
        },
        readWebBaseUrl = { requireNotNull(entryPoint).preferences().webBaseUrl },
        readThemeMode = { requireNotNull(entryPoint).preferences().themeMode.firstOrNull() ?: ThemeMode.SYSTEM },
        readUserLogin = {
            requireNotNull(entryPoint)
                .preferences()
                .cachedUserFlow
                .firstOrNull()
                ?.login
        },
        onSignedOut = onSignedOut,
        onError = onError,
        load = { userLogin, themeMode, webBaseUrl ->
            val ep = requireNotNull(entryPoint)
            load(
                WidgetBootstrapContext(appContext, ep.repository(), ep.preferences(), userLogin, themeMode, webBaseUrl),
            )
        },
    )
}

@Suppress("LongParameterList")
internal suspend fun <T> loadWidgetSnapshot(
    awaitPreload: suspend () -> Unit,
    readWebBaseUrl: suspend () -> String,
    readThemeMode: suspend () -> ThemeMode,
    readUserLogin: suspend () -> String?,
    onSignedOut: (themeMode: ThemeMode, webBaseUrl: String) -> T,
    onError: (isSignedIn: Boolean, themeMode: ThemeMode) -> T,
    load: suspend (userLogin: String, themeMode: ThemeMode, webBaseUrl: String) -> T,
): T {
    var resolvedThemeMode = ThemeMode.SYSTEM
    var resolvedSignedIn = false
    return try {
        awaitPreload()
        val webBaseUrl = readWebBaseUrl()
        resolvedThemeMode = readThemeMode()
        val userLogin = readUserLogin()
        if (userLogin.isNullOrBlank()) return onSignedOut(resolvedThemeMode, webBaseUrl)
        resolvedSignedIn = true
        load(userLogin, resolvedThemeMode, webBaseUrl)
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Throwable) {
        onError(resolvedSignedIn, resolvedThemeMode)
    }
}

internal suspend fun cleanupWidgetConfig(
    context: Context,
    glanceId: GlanceId,
    clear: suspend (UserPreferencesDataStore, Int) -> Unit,
) {
    runCatching {
        val appContext = context.applicationContext
        val appWidgetId = GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
        val entryPoint = EntryPointAccessors.fromApplication(appContext, LitHubWidgetEntryPoint::class.java)
        clear(entryPoint.preferences(), appWidgetId)
    }.onFailure { if (it is CancellationException) throw it }
}

internal data class ContributionCalendarSnapshot(
    val isSignedIn: Boolean = false,
    val loadError: Boolean = false,
    val userLogin: String = "",
    val webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val calendar: ContributionCalendar = ContributionCalendar(),
)

internal suspend fun loadContributionCalendarSnapshot(context: Context): ContributionCalendarSnapshot =
    loadWidgetSnapshot(
        context = context,
        onSignedOut = { themeMode, webBaseUrl ->
            ContributionCalendarSnapshot(isSignedIn = false, webBaseUrl = webBaseUrl, themeMode = themeMode)
        },
        onError = { isSignedIn, themeMode ->
            ContributionCalendarSnapshot(isSignedIn = isSignedIn, loadError = true, themeMode = themeMode)
        },
    ) { bootstrap ->
        loadContributionCalendarSnapshot(
            readThemeMode = { bootstrap.themeMode },
            readUserLogin = { bootstrap.userLogin },
            resolveAccountKey = { resolveWidgetAccountKey(bootstrap.preferences, it) },
            readCachedEntry = { bootstrap.preferences.getCachedContributionCalendarEntry(it) },
            fetchCalendar = { bootstrap.repository.getUserContributionCalendar(it) },
            saveCachedEntry = { key, cal -> bootstrap.preferences.saveCachedContributionCalendarEntry(key, cal) },
            readWebBaseUrl = { bootstrap.webBaseUrl },
        )
    }

@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod", "NestedBlockDepth", "ThrowsCount")
internal suspend fun loadContributionCalendarSnapshot(
    readThemeMode: suspend () -> ThemeMode,
    readUserLogin: suspend () -> String?,
    resolveAccountKey: suspend (login: String) -> String,
    readCachedEntry: suspend (accountKey: String) -> ContributionCalendarCacheEntry?,
    fetchCalendar: suspend (login: String) -> Result<ContributionCalendar>,
    saveCachedEntry: suspend (accountKey: String, calendar: ContributionCalendar) -> Unit,
    ttlMs: Long = ContributionCalendarCacheEntry.DEFAULT_TTL_MS,
    nowMs: Long = System.currentTimeMillis(),
    readWebBaseUrl: suspend () -> String = {
        com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL
    },
): ContributionCalendarSnapshot {
    var resolvedThemeMode = ThemeMode.SYSTEM
    var resolvedSignedIn = false
    return try {
        resolvedThemeMode = readThemeMode()
        val resolvedWebBaseUrl = readWebBaseUrl()
        val userLogin = readUserLogin()
        if (userLogin.isNullOrBlank()) {
            return ContributionCalendarSnapshot(
                isSignedIn = false,
                webBaseUrl = resolvedWebBaseUrl,
                themeMode = resolvedThemeMode,
            )
        }
        resolvedSignedIn = true

        val accountKey = resolveAccountKey(userLogin)
        val cachedEntry = readCachedEntry(accountKey)
        var calendar = cachedEntry?.calendar
        var networkFailed = false
        val shouldFetch =
            cachedEntry == null ||
                cachedEntry.calendar.isEmpty ||
                !cachedEntry.isFresh(ttlMs = ttlMs, nowMs = nowMs)
        if (shouldFetch) {
            val fetchResult =
                try {
                    fetchCalendar(userLogin)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }
            val fetched = fetchResult.getOrNull()
            if (fetched != null && !fetched.isEmpty) {
                calendar = fetched
                try {
                    saveCachedEntry(accountKey, fetched)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Best-effort cache write; widget can still render fetched data.
                }
            } else if (fetchResult.isFailure) {
                networkFailed = true
            }
        }

        ContributionCalendarSnapshot(
            isSignedIn = true,
            loadError = networkFailed && (calendar == null || calendar.isEmpty),
            userLogin = userLogin,
            webBaseUrl = resolvedWebBaseUrl,
            themeMode = resolvedThemeMode,
            calendar = calendar ?: ContributionCalendar(),
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Throwable) {
        ContributionCalendarSnapshot(
            isSignedIn = resolvedSignedIn,
            loadError = true,
            themeMode = resolvedThemeMode,
        )
    }
}

internal suspend fun refreshAllWidgets(
    readCachedUserLogin: suspend () -> String?,
    refreshAll: suspend () -> Result<Unit>,
    resolveAccountKey: suspend (login: String) -> String,
    fetchForceRefreshedCalendar: suspend (login: String) -> Result<ContributionCalendar>,
    saveCachedCalendar: suspend (accountKey: String, calendar: ContributionCalendar) -> Unit,
    updateWidgets: suspend () -> Unit,
) {
    suspend fun fetchAndCacheCalendar(login: String) {
        val accountKey = resolveAccountKey(login)
        fetchForceRefreshedCalendar(login).fold(
            onSuccess = { calendar ->
                saveCachedCalendar(accountKey, calendar)
            },
            onFailure = {},
        )
    }

    runCatching {
        val initialLogin = readCachedUserLogin()?.takeIf { it.isNotBlank() }
        coroutineScope {
            launch {
                runCatching { refreshAll() }
                    .fold(onSuccess = {}, onFailure = { if (it is CancellationException) throw it })
            }
            if (initialLogin != null) {
                launch {
                    runCatching { fetchAndCacheCalendar(initialLogin) }
                        .fold(onSuccess = {}, onFailure = { if (it is CancellationException) throw it })
                }
            }
        }
        if (initialLogin == null) {
            val refreshedLogin = readCachedUserLogin()?.takeIf { it.isNotBlank() }
            if (refreshedLogin != null) {
                runCatching { fetchAndCacheCalendar(refreshedLogin) }
                    .fold(onSuccess = {}, onFailure = { if (it is CancellationException) throw it })
            }
        }
    }.fold(onSuccess = {}, onFailure = { if (it is CancellationException) throw it })

    updateWidgets()
}

class RefreshAllWidgetsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val entryPoint =
            runCatching {
                EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    LitHubWidgetEntryPoint::class.java,
                )
            }.onFailure { if (it is CancellationException) throw it }.getOrNull()

        if (entryPoint == null) {
            LitHubWidgetUpdater.updateAll(context)
            return
        }

        val repository = entryPoint.repository()
        val preferences = entryPoint.preferences()
        refreshAllWidgets(
            readCachedUserLogin = { preferences.cachedUserFlow.firstOrNull()?.login },
            refreshAll = { repository.refreshAll(force = true) },
            resolveAccountKey = { login -> resolveWidgetAccountKey(preferences, login) },
            fetchForceRefreshedCalendar = { login ->
                repository.withForceRefresh {
                    repository.getUserContributionCalendar(login)
                }
            },
            saveCachedCalendar = { accountKey, calendar ->
                preferences.saveCachedContributionCalendarEntry(accountKey, calendar)
            },
            updateWidgets = { LitHubWidgetUpdater.updateAll(context) },
        )
    }
}

class CycleSpotlightRepoAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        runCatching {
            val entryPoint =
                EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    LitHubWidgetEntryPoint::class.java,
                )
            val preferences = entryPoint.preferences()
            val current = preferences.spotlightRepoIndex.firstOrNull() ?: 0
            val next = if (current == Int.MAX_VALUE) 0 else current + 1
            preferences.setSpotlightRepoIndex(next)
        }.getOrElse { }
        runCatching { RepoSpotlightWidget().updateAll(context.applicationContext) }.getOrElse { }
    }
}

internal data class LitHubWidgetPalette(
    val surface: ColorProvider,
    val primaryInk: ColorProvider,
    val secondaryInk: ColorProvider,
    val mutedInk: ColorProvider,
    val accent: ColorProvider,
    val emerald: ColorProvider,
    val amber: ColorProvider,
    val purple: ColorProvider,
    val heatmapLevels: List<ColorProvider>,
)

internal object LitHubWidgetColors {
    // Elevated Obsidian Dark
    val DarkSurface = Color(0xFF161920)
    val DarkPrimaryInk = Color(0xFFF3F5F8)
    val DarkSecondaryInk = Color(0xFF9CA3AF)
    val DarkMutedInk = Color(0xFF6B7280)
    val DarkAccent = Color(0xFF58A6FF)
    val DarkEmerald = Color(0xFF3FB950)
    val DarkAmber = Color(0xFFE3B341)
    val DarkPurple = Color(0xFFA371F7)

    // Crisp Editorial Light
    val LightSurface = Color(0xFFFFFFFF)
    val LightPrimaryInk = Color(0xFF0F172A)
    val LightSecondaryInk = Color(0xFF475569)
    val LightMutedInk = Color(0xFF8896A8)
    val LightAccent = Color(0xFF2574E8)
    val LightEmerald = Color(0xFF1A8754)
    val LightAmber = Color(0xFFD9820B)
    val LightPurple = Color(0xFF7552BF)

    // GitHub 5-level heatmap palettes tuned for #161920 / #FFFFFF
    val DarkHeatmapArgb =
        intArrayOf(
            0xFF222732.toInt(),
            0xFF0E4429.toInt(),
            0xFF006D32.toInt(),
            0xFF26A641.toInt(),
            0xFF39D353.toInt(),
        )
    val LightHeatmapArgb =
        intArrayOf(
            0xFFECEFF4.toInt(),
            0xFF9BE9A8.toInt(),
            0xFF40C463.toInt(),
            0xFF30A14E.toInt(),
            0xFF216E39.toInt(),
        )

    // 7-day rhythm bar palettes
    val DarkRhythmArgb =
        intArrayOf(
            0xFF252B37.toInt(),
            0xFF196C2E.toInt(),
            0xFF26A641.toInt(),
            0xFF3FB950.toInt(),
            0xFF39D353.toInt(),
        )
    val LightRhythmArgb =
        intArrayOf(
            0xFFE5E9F0.toInt(),
            0xFF9BE9A8.toInt(),
            0xFF40C463.toInt(),
            0xFF2EA043.toInt(),
            0xFF1A8754.toInt(),
        )

    fun paletteFor(themeMode: ThemeMode): LitHubWidgetPalette {
        fun resolve(
            light: Color,
            dark: Color,
        ): ColorProvider =
            when (themeMode) {
                ThemeMode.DARK -> FixedColorProvider(dark)
                ThemeMode.LIGHT -> FixedColorProvider(light)
                ThemeMode.SYSTEM -> DayNightColorProvider(day = light, night = dark)
            }

        val heatmapLevels =
            (0..4).map { level ->
                resolve(
                    light = Color(LightHeatmapArgb[level]),
                    dark = Color(DarkHeatmapArgb[level]),
                )
            }

        return LitHubWidgetPalette(
            surface = resolve(LightSurface, DarkSurface),
            primaryInk = resolve(LightPrimaryInk, DarkPrimaryInk),
            secondaryInk = resolve(LightSecondaryInk, DarkSecondaryInk),
            mutedInk = resolve(LightMutedInk, DarkMutedInk),
            accent = resolve(LightAccent, DarkAccent),
            emerald = resolve(LightEmerald, DarkEmerald),
            amber = resolve(LightAmber, DarkAmber),
            purple = resolve(LightPurple, DarkPurple),
            heatmapLevels = heatmapLevels,
        )
    }

    fun cardDrawableRes(themeMode: ThemeMode): Int =
        when (themeMode) {
            ThemeMode.DARK -> R.drawable.widget_card_dark
            ThemeMode.LIGHT -> R.drawable.widget_card_light
            ThemeMode.SYSTEM -> R.drawable.widget_card_surface
        }

    fun isDarkModeActive(
        context: Context,
        themeMode: ThemeMode,
    ): Boolean =
        when (themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> {
                val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightMask == Configuration.UI_MODE_NIGHT_YES
            }
        }
}

@Composable
internal fun EditorialWidgetCard(
    themeMode: ThemeMode,
    contentPadding: Dp = 16.dp,
    modifier: GlanceModifier = GlanceModifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(ImageProvider(LitHubWidgetColors.cardDrawableRes(themeMode)))
                .padding(contentPadding),
        verticalAlignment = Alignment.Top,
        content = content,
    )
}

@Composable
internal fun EditorialSignedOutState(
    context: Context,
    palette: LitHubWidgetPalette,
    onOpenApp: Action,
) {
    Column(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .clickable(onOpenApp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = context.getString(R.string.widget_sign_in_title),
            maxLines = 1,
            style =
                TextStyle(
                    color = palette.primaryInk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = context.getString(R.string.widget_sign_in_subtitle),
            maxLines = 2,
            style =
                TextStyle(
                    color = palette.mutedInk,
                    fontSize = 12.sp,
                ),
        )
    }
}

@Composable
internal fun EditorialErrorState(
    context: Context,
    palette: LitHubWidgetPalette,
    onRetry: Action,
) {
    Column(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .clickable(onRetry),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = context.getString(R.string.widget_error_title),
            maxLines = 1,
            style =
                TextStyle(
                    color = palette.primaryInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = context.getString(R.string.widget_error_subtitle),
            maxLines = 2,
            style =
                TextStyle(
                    color = palette.mutedInk,
                    fontSize = 12.sp,
                ),
        )
    }
}

@Composable
internal fun EditorialStatusCard(
    context: Context,
    themeMode: ThemeMode,
    palette: LitHubWidgetPalette,
    isError: Boolean,
    onRetry: Action = actionRunCallback<RefreshAllWidgetsAction>(),
    onOpenApp: Action = actionStartActivity(tabIntent(context, "today")),
) {
    EditorialWidgetCard(themeMode = themeMode) {
        if (isError) {
            EditorialErrorState(
                context = context,
                palette = palette,
                onRetry = onRetry,
            )
        } else {
            EditorialSignedOutState(
                context = context,
                palette = palette,
                onOpenApp = onOpenApp,
            )
        }
    }
}

@Composable
internal fun EditorialListHeader(
    context: Context,
    title: String,
    count: Int,
    palette: LitHubWidgetPalette,
    onHeaderClick: Action,
    onRefresh: Action,
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                GlanceModifier
                    .defaultWeight()
                    .clickable(onHeaderClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                maxLines = 1,
                style =
                    TextStyle(
                        color = palette.secondaryInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
            )
            if (count > 0) {
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = count.toString(),
                    maxLines = 1,
                    style =
                        TextStyle(
                            color = palette.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                )
            }
        }
        Box(
            modifier =
                GlanceModifier
                    .size(34.dp)
                    .clickable(onRefresh),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_refresh),
                contentDescription = context.getString(R.string.widget_refresh),
                colorFilter = ColorFilter.tint(palette.mutedInk),
                modifier = GlanceModifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun EditorialEmptyState(
    title: String,
    palette: LitHubWidgetPalette,
    onClick: Action,
    titleFontSize: TextUnit = 14.sp,
    subtitle: String? = null,
) {
    Column(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .clickable(onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_check),
            contentDescription = title,
            colorFilter = ColorFilter.tint(palette.accent),
            modifier = GlanceModifier.size(22.dp),
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        Text(
            text = title,
            maxLines = 1,
            style =
                TextStyle(
                    color = palette.primaryInk,
                    fontSize = titleFontSize,
                    fontWeight = FontWeight.Medium,
                ),
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = subtitle,
                maxLines = 1,
                style =
                    TextStyle(
                        color = palette.mutedInk,
                        fontSize = 11.sp,
                    ),
            )
        }
    }
}

@Composable
internal fun EditorialStatusDotRow(
    title: String,
    subtitle: String?,
    dotColor: ColorProvider,
    palette: LitHubWidgetPalette,
    onClick: Action,
    showSubtitle: Boolean,
) {
    Row(
        modifier =
            GlanceModifier
                .fillMaxWidth()
                .clickable(onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                GlanceModifier
                    .size(8.dp)
                    .cornerRadius(4.dp)
                    .background(dotColor),
        ) {}
        Spacer(modifier = GlanceModifier.width(10.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = title,
                maxLines = 1,
                style =
                    TextStyle(
                        color = palette.primaryInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
            )
            if (showSubtitle && !subtitle.isNullOrBlank()) {
                Spacer(modifier = GlanceModifier.height(1.dp))
                Text(
                    text = subtitle,
                    maxLines = 1,
                    style =
                        TextStyle(
                            color = palette.mutedInk,
                            fontSize = 11.sp,
                        ),
                )
            }
        }
    }
}

internal fun trackedFilterDisplayLabel(
    context: Context,
    filter: TrackedFilter,
): String =
    when (filter) {
        TrackedFilter.ASSIGNED -> context.getString(R.string.widget_tracked_filter_assigned)
        TrackedFilter.REVIEW_REQUESTED -> context.getString(R.string.widget_tracked_filter_review)
        TrackedFilter.AUTHORED -> context.getString(R.string.widget_tracked_filter_created)
        TrackedFilter.MENTIONED -> context.getString(R.string.widget_tracked_filter_mentioned)
        TrackedFilter.MAINTAINED -> context.getString(R.string.widget_tracked_filter_maintained)
        TrackedFilter.PINNED -> context.getString(R.string.widget_tracked_filter_pinned)
    }

internal fun trackedKindDisplayLabel(
    context: Context,
    kind: TrackedItemKind,
): String =
    when (kind) {
        TrackedItemKind.ALL -> context.getString(R.string.widget_tracked_kind_all)
        TrackedItemKind.PR -> context.getString(R.string.widget_tracked_kind_pr)
        TrackedItemKind.ISSUE -> context.getString(R.string.widget_tracked_kind_issue)
    }

internal fun tabIntent(
    context: Context,
    tab: String,
): Intent =
    Intent(Intent.ACTION_VIEW, "lithub://tab/$tab".toUri(), context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

internal fun githubUrlIntent(
    context: Context,
    url: String,
): Intent =
    Intent(Intent.ACTION_VIEW, url.toUri(), context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

data class ContributionStats(
    val totalContributions: Int,
    val currentStreak: Int,
    val todayCount: Int,
    val recentWeeks: List<List<ContributionDay>>,
)

object LitHubWidgetLogic {
    fun computeContributionStats(
        calendar: ContributionCalendar,
        todayIsoDate: String = LocalDate.now().toString(),
    ): ContributionStats {
        val allDays = calendar.weeks.flatten().filter { it.date.isNotBlank() }
        if (allDays.isEmpty()) {
            return ContributionStats(
                totalContributions = calendar.totalContributions,
                currentStreak = 0,
                todayCount = 0,
                recentWeeks = calendar.weeks,
            )
        }

        val countByDate = HashMap<String, Int>(allDays.size)
        for (day in allDays) {
            countByDate[day.date] = day.count
        }

        val todayCount = countByDate[todayIsoDate] ?: 0
        val today = runCatching { LocalDate.parse(todayIsoDate) }.getOrNull()
        var streak = 0
        if (today != null) {
            var cursor = if (todayCount > 0) today else today.minusDays(1)
            while ((countByDate[cursor.toString()] ?: 0) > 0) {
                streak += 1
                cursor = cursor.minusDays(1)
            }
        }

        return ContributionStats(
            totalContributions = calendar.totalContributions,
            currentStreak = streak,
            todayCount = todayCount,
            recentWeeks = calendar.weeks,
        )
    }

    fun extractLastSevenDays(
        calendar: ContributionCalendar,
        todayIsoDate: String = LocalDate.now().toString(),
    ): List<ContributionDay> {
        val dayByDate = HashMap<String, ContributionDay>()
        for (week in calendar.weeks) {
            for (day in week) {
                if (day.date.isNotBlank()) {
                    dayByDate[day.date] = day
                }
            }
        }

        val today =
            runCatching { LocalDate.parse(todayIsoDate) }.getOrNull()
                ?: return List(7) { ContributionDay(date = "", count = 0, level = 0) }

        return (6L downTo 0L).map { daysAgo ->
            val dateStr = today.minusDays(daysAgo).toString()
            dayByDate[dateStr] ?: ContributionDay(date = dateStr, count = 0, level = 0)
        }
    }

    fun resolvePinnedRepos(
        all: List<RepoSummary>,
        pinnedIds: List<String>,
    ): List<RepoSummary> {
        if (pinnedIds.isEmpty() || all.isEmpty()) return emptyList()
        val byId = all.associateBy { it.id }
        return pinnedIds.mapNotNull { id -> byId[id]?.copy(isPinned = true) }
    }

    fun selectDisplayRepos(
        pinned: List<RepoSummary>,
        all: List<RepoSummary>,
        limit: Int,
    ): List<RepoSummary> {
        if (limit <= 0) return emptyList()
        val seen = HashSet<String>(minOf(limit, 64) * 2)
        val result = ArrayList<RepoSummary>(minOf(limit, 64))

        for (repo in pinned) {
            if (result.size >= limit) return result
            val key = repo.fullName.lowercase(Locale.US)
            if (seen.add(key)) {
                result.add(repo)
            }
        }

        if (result.size < limit) {
            val sortedFallback = all.sortedByDescending { it.starsCount }
            for (repo in sortedFallback) {
                if (result.size >= limit) break
                val key = repo.fullName.lowercase(Locale.US)
                if (seen.add(key)) {
                    result.add(repo)
                }
            }
        }

        return result
    }

    fun pickSpotlightRepos(
        pinned: List<RepoSummary>,
        all: List<RepoSummary>,
        selectedIndex: Int,
    ): Pair<RepoSummary?, List<RepoSummary>> {
        val candidates =
            selectDisplayRepos(
                pinned = pinned,
                all = all,
                limit = pinned.size + all.size,
            )
        if (candidates.isEmpty()) return null to emptyList()

        val normalizedIndex = Math.floorMod(selectedIndex, candidates.size)
        val primary = candidates[normalizedIndex]
        val runnerUpCount = minOf(2, candidates.size - 1)
        val runnerUps =
            if (runnerUpCount > 0) {
                (1..runnerUpCount).map { offset ->
                    candidates[(normalizedIndex + offset) % candidates.size]
                }
            } else {
                emptyList()
            }
        return primary to runnerUps
    }

    private val GITHUB_OWNER_REGEX = Regex("""^[A-Za-z0-9](?:[A-Za-z0-9]|-(?=[A-Za-z0-9])){0,38}$""")
    private val GITHUB_REPO_REGEX = Regex("""^[A-Za-z0-9._-]{1,100}$""")
    private val GITHUB_URL_PREFIX_REGEX =
        Regex(
            """^(?:https?://)?(?:www\.)?github\.com/""",
            RegexOption.IGNORE_CASE,
        )

    /**
     * Normalizes either `owner/repo` or a GitHub repository URL (e.g. `https://github.com/owner/repo.git/`)
     * into canonical `owner/repo` form, or returns null when invalid.
     */
    fun normalizeOwnerRepo(input: String): String? {
        var cleaned = input.trim()
        if (cleaned.isEmpty()) return null

        if (GITHUB_URL_PREFIX_REGEX.containsMatchIn(cleaned)) {
            cleaned = cleaned.replaceFirst(GITHUB_URL_PREFIX_REGEX, "")
            cleaned = cleaned.substringBefore('?').substringBefore('#')
        } else if (cleaned.contains("://")) {
            return null
        }

        cleaned = cleaned.trimEnd('/').removeSuffix(".git").trimEnd('/')
        val parts = cleaned.split('/')
        if (parts.size != 2) return null

        val owner = parts[0]
        val repo = parts[1]
        if (!GITHUB_OWNER_REGEX.matches(owner)) return null
        if (!GITHUB_REPO_REGEX.matches(repo)) return null
        if (repo == "." || repo == ".." || repo.contains("..") || repo.endsWith('.')) return null
        return "$owner/$repo"
    }

    fun isValidOwnerRepo(input: String): Boolean = normalizeOwnerRepo(input) != null

    /**
     * Resolves a configured `owner/repo` (or URL) against local pinned and cached repositories.
     * Returns null when not cached locally so callers can fetch details or show an unknown state
     * instead of fabricating misleading `0 ★` metrics.
     */
    fun resolveConfiguredRepo(
        configuredRepoFullName: String,
        pinned: List<RepoSummary>,
        all: List<RepoSummary>,
    ): RepoSummary? {
        val normalized = normalizeOwnerRepo(configuredRepoFullName) ?: return null
        return pinned.firstOrNull { it.fullName.equals(normalized, ignoreCase = true) }
            ?: all.firstOrNull { it.fullName.equals(normalized, ignoreCase = true) }
    }

    /**
     * Formats the header label for the tracked widget (e.g. `Assigned · PRs`, `Maintained · Issues (3)`).
     */
    fun formatTrackedHeaderLabel(
        filterLabel: String,
        kindLabel: String?,
        watchedReposCount: Int = 0,
    ): String =
        buildString {
            append(filterLabel.trim())
            if (!kindLabel.isNullOrBlank()) {
                append(" · ")
                append(kindLabel.trim())
            }
            if (watchedReposCount > 0) {
                append(" (")
                append(watchedReposCount)
                append(')')
            }
        }

    fun formatCompactCount(count: Int): String {
        val safe = count.coerceAtLeast(0)
        return when {
            safe >= 1_000_000 -> {
                val m = safe / 1_000_000.0
                String.format(Locale.US, "%.1fM", m).removeSuffix(".0M").let {
                    if (it.endsWith("M")) it else "${it}M"
                }
            }
            safe >= 10_000 -> "${safe / 1_000}k"
            safe >= 1_000 -> {
                val k = safe / 1_000.0
                val formatted = String.format(Locale.US, "%.1f", k)
                "${formatted.removeSuffix(".0")}k"
            }
            else -> safe.toString()
        }
    }

    fun formatNumberWithCommas(count: Int): String = String.format(Locale.US, "%,d", count.coerceAtLeast(0))

    private val RELATIVE_TIME_REGEX = Regex("""^(\d+)\s*(s|m|h|d|w|mo|y)(?:\s+ago)?$""", RegexOption.IGNORE_CASE)

    fun formatRelativeTime(
        raw: String,
        isChinese: Boolean,
    ): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val targetLocale = if (isChinese) Locale.SIMPLIFIED_CHINESE else Locale.US
        val formattedIso =
            com.lithub.android.core.designsystem.component.formatRelativeTime(
                raw = trimmed,
                locale = targetLocale,
            )
        if (formattedIso != trimmed) {
            return formattedIso
        }
        if (!isChinese) return trimmed
        if (trimmed.equals("just now", ignoreCase = true) || trimmed.equals("now", ignoreCase = true)) {
            return "刚刚"
        }
        val match = RELATIVE_TIME_REGEX.matchEntire(trimmed) ?: return trimmed
        val value = match.groupValues[1]
        val unit = match.groupValues[2].lowercase(Locale.US)
        return when (unit) {
            "s" -> "${value}秒前"
            "m" -> "${value}分钟前"
            "h" -> "${value}小时前"
            "d" -> "${value}天前"
            "w" -> "${value}周前"
            "mo" -> "${value}个月前"
            "y" -> "${value}年前"
            else -> trimmed
        }
    }

    fun renderHeatmapBitmap(
        weeks: List<List<ContributionDay>>,
        columns: Int,
        isDark: Boolean,
        widthPx: Int,
        heightPx: Int,
    ): Bitmap {
        val safeCols = columns.coerceAtLeast(1)
        val rows = 7
        val safeW = widthPx.coerceAtLeast(safeCols * 4)
        val safeH = heightPx.coerceAtLeast(rows * 4)

        val bitmap = createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val levelColors =
            if (isDark) {
                LitHubWidgetColors.DarkHeatmapArgb
            } else {
                LitHubWidgetColors.LightHeatmapArgb
            }

        val recent = if (weeks.size > safeCols) weeks.takeLast(safeCols) else weeks
        val leftPadCount = (safeCols - recent.size).coerceAtLeast(0)

        val gapRatio = 0.24f
        val tileSizeW = safeW.toFloat() / (safeCols + gapRatio * (safeCols - 1))
        val tileSizeH = safeH.toFloat() / (rows + gapRatio * (rows - 1))
        val tileSize = minOf(tileSizeW, tileSizeH).coerceAtLeast(2f)
        val gap = tileSize * gapRatio
        val radius = tileSize * 0.28f

        val gridW = tileSize * safeCols + gap * (safeCols - 1)
        val gridH = tileSize * rows + gap * (rows - 1)
        val offsetX = (safeW - gridW) / 2f
        val offsetY = (safeH - gridH) / 2f

        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }

        for (col in 0 until safeCols) {
            val weekIndex = col - leftPadCount
            val week = if (weekIndex in recent.indices) recent[weekIndex] else emptyList()
            val left = offsetX + col * (tileSize + gap)
            for (row in 0 until rows) {
                val level = week.getOrNull(row)?.level?.coerceIn(0, 4) ?: 0
                paint.color = levelColors[level]
                val top = offsetY + row * (tileSize + gap)
                canvas.drawRoundRect(
                    left,
                    top,
                    left + tileSize,
                    top + tileSize,
                    radius,
                    radius,
                    paint,
                )
            }
        }

        return bitmap
    }

    fun renderSevenDayRhythmBitmap(
        days: List<ContributionDay>,
        isDark: Boolean,
        widthPx: Int,
        heightPx: Int,
    ): Bitmap {
        val count = 7
        val safeW = widthPx.coerceAtLeast(count * 8)
        val safeH = heightPx.coerceAtLeast(12)

        val bitmap = createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette =
            if (isDark) {
                LitHubWidgetColors.DarkRhythmArgb
            } else {
                LitHubWidgetColors.LightRhythmArgb
            }

        val normalized =
            if (days.size >= count) {
                days.takeLast(count)
            } else {
                List(count - days.size) { ContributionDay(date = "", count = 0, level = 0) } + days
            }

        val gapRatio = 0.36f
        val barWidth = safeW.toFloat() / (count + gapRatio * (count - 1))
        val gap = barWidth * gapRatio
        val totalW = barWidth * count + gap * (count - 1)
        val offsetX = (safeW - totalW) / 2f

        val heightFractions = floatArrayOf(0.28f, 0.48f, 0.66f, 0.84f, 1.0f)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }

        for (i in 0 until count) {
            val day = normalized[i]
            val level =
                when {
                    day.count <= 0 && day.level <= 0 -> 0
                    day.level > 0 -> day.level.coerceIn(1, 4)
                    else -> 1
                }
            val barH = (safeH * heightFractions[level]).coerceAtLeast(4f)
            val left = offsetX + i * (barWidth + gap)
            val top = safeH - barH
            val radius = minOf(barWidth, barH) / 2f

            paint.color = palette[level]
            canvas.drawRoundRect(
                left,
                top,
                left + barWidth,
                safeH.toFloat(),
                radius,
                radius,
                paint,
            )
        }

        return bitmap
    }
}
