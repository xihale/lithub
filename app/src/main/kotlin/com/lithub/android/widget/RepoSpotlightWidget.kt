package com.lithub.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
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
import com.lithub.android.R
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.firstOrNull

private data class RepoSpotlightSnapshot(
    val isSignedIn: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val primaryRepo: RepoSummary? = null,
    val runnerUpRepos: List<RepoSummary> = emptyList(),
    val canCycle: Boolean = false,
)

class RepoSpotlightWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(130.dp, 110.dp),
            DpSize(250.dp, 110.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context, id)
        provideContent {
            RepoSpotlightContent(context = context, snapshot = snapshot)
        }
    }

    override suspend fun onDelete(context: Context, glanceId: GlanceId) {
        super.onDelete(context, glanceId)
        runCatching {
            val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                LitHubWidgetEntryPoint::class.java,
            )
            entryPoint.preferences().setWidgetRepo(appWidgetId, null)
        }
    }

    private suspend fun loadSnapshot(
        context: Context,
        id: GlanceId,
    ): RepoSpotlightSnapshot {
        return runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                LitHubWidgetEntryPoint::class.java,
            )
            val repo = entryPoint.repository()
            val prefs = entryPoint.preferences()
            val themeMode = prefs.themeMode.firstOrNull() ?: ThemeMode.SYSTEM
            val user = prefs.cachedUserFlow.firstOrNull()
            if (user == null || user.login.isBlank()) {
                return@runCatching RepoSpotlightSnapshot(
                    isSignedIn = false,
                    themeMode = themeMode,
                )
            }

            val pinned = repo.observePinnedRepos().firstOrNull().orEmpty()
            val all = repo.observeAllRepos().firstOrNull().orEmpty()

            val appWidgetId = runCatching {
                GlanceAppWidgetManager(context).getAppWidgetId(id)
            }.getOrNull()
            val configuredRepoFullName = appWidgetId?.let { prefs.getWidgetRepo(it) }

            if (!configuredRepoFullName.isNullOrBlank()) {
                val configuredPrimary = resolveConfiguredRepo(
                    configuredRepoFullName = configuredRepoFullName,
                    pinned = pinned,
                    all = all,
                )
                if (configuredPrimary != null) {
                    val runnerUps = LitHubWidgetLogic.selectDisplayRepos(
                        pinned = pinned,
                        all = all,
                        limit = pinned.size + all.size,
                    ).filterNot {
                        it.fullName.equals(configuredPrimary.fullName, ignoreCase = true)
                    }.take(2)
                    return@runCatching RepoSpotlightSnapshot(
                        isSignedIn = true,
                        themeMode = themeMode,
                        primaryRepo = configuredPrimary,
                        runnerUpRepos = runnerUps,
                        canCycle = false,
                    )
                }
            }

            val selectedIndex = prefs.spotlightRepoIndex.firstOrNull() ?: 0
            val (primary, runnerUps) = LitHubWidgetLogic.pickSpotlightRepos(
                pinned = pinned,
                all = all,
                selectedIndex = selectedIndex,
            )

            RepoSpotlightSnapshot(
                isSignedIn = true,
                themeMode = themeMode,
                primaryRepo = primary,
                runnerUpRepos = runnerUps,
                canCycle = runnerUps.isNotEmpty(),
            )
        }.getOrDefault(RepoSpotlightSnapshot())
    }

    private fun resolveConfiguredRepo(
        configuredRepoFullName: String,
        pinned: List<RepoSummary>,
        all: List<RepoSummary>,
    ): RepoSummary? {
        val matched = pinned.firstOrNull {
            it.fullName.equals(configuredRepoFullName, ignoreCase = true)
        } ?: all.firstOrNull {
            it.fullName.equals(configuredRepoFullName, ignoreCase = true)
        }
        if (matched != null) return matched

        val parts = configuredRepoFullName.trim().split('/')
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return null
        return RepoSummary(
            id = configuredRepoFullName.trim(),
            owner = parts[0].trim(),
            name = parts[1].trim(),
            description = "",
            primaryLanguage = "",
            languageColorHex = 0L,
            starsCount = 0,
            forksCount = 0,
            openIssuesCount = 0,
            openPrsCount = 0,
        )
    }
}

@Composable
private fun RepoSpotlightContent(
    context: Context,
    snapshot: RepoSpotlightSnapshot,
) {
    val size = LocalSize.current
    val isWide = size.width >= 200.dp
    val palette = LitHubWidgetColors.paletteFor(snapshot.themeMode)
    val openToday = actionStartActivity(tabIntent(context, "today"))
    val openExplore = actionStartActivity(tabIntent(context, "explore"))

    EditorialWidgetCard(themeMode = snapshot.themeMode) {
        if (!snapshot.isSignedIn) {
            EditorialSignedOutState(
                context = context,
                palette = palette,
                onOpenApp = openToday,
            )
            return@EditorialWidgetCard
        }

        val primary = snapshot.primaryRepo
        if (primary == null) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openExplore),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = context.getString(R.string.widget_no_repos),
                    maxLines = 2,
                    style = TextStyle(
                        color = palette.mutedInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
            return@EditorialWidgetCard
        }

        if (isWide && snapshot.runnerUpRepos.isNotEmpty()) {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrimaryRepoSpotlightColumn(
                    context = context,
                    repo = primary,
                    palette = palette,
                    canCycle = snapshot.canCycle,
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight(),
                )
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .padding(start = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    snapshot.runnerUpRepos.take(2).forEachIndexed { index, runnerUp ->
                        if (index > 0) {
                            Spacer(modifier = GlanceModifier.height(12.dp))
                        }
                        RunnerUpRepoRow(
                            context = context,
                            repo = runnerUp,
                            palette = palette,
                        )
                    }
                }
            }
        } else {
            PrimaryRepoSpotlightColumn(
                context = context,
                repo = primary,
                palette = palette,
                canCycle = snapshot.canCycle,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun PrimaryRepoSpotlightColumn(
    context: Context,
    repo: RepoSummary,
    palette: LitHubWidgetPalette,
    canCycle: Boolean,
    modifier: GlanceModifier = GlanceModifier,
) {
    val openRepo = actionStartActivity(
        githubUrlIntent(context, "https://github.com/${repo.fullName}"),
    )
    val langColor = languageDotColor(repo, palette)
    val langLabel = repo.primaryLanguage.ifBlank { repo.owner }
    val forksText = context.getString(
        R.string.widget_forks_short,
        LitHubWidgetLogic.formatCompactCount(repo.forksCount),
    )

    Column(
        modifier = modifier.clickable(openRepo),
        verticalAlignment = Alignment.Top,
    ) {
        // Top row: language dot + name + optional cycle chevron
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .size(8.dp)
                    .cornerRadius(4.dp)
                    .background(langColor),
            ) {}
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = langLabel,
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(
                    color = palette.mutedInk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            if (canCycle) {
                Box(
                    modifier = GlanceModifier
                        .padding(start = 4.dp)
                        .clickable(actionRunCallback<CycleSpotlightRepoAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_chevron),
                        contentDescription = context.getString(R.string.widget_next_repo),
                        colorFilter = ColorFilter.tint(palette.mutedInk),
                        modifier = GlanceModifier.size(16.dp),
                    )
                }
            }
        }

        // Center Hero: massive star count + amber star icon
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = LitHubWidgetLogic.formatCompactCount(repo.starsCount),
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.primaryInk,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_star),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(palette.amber),
                    modifier = GlanceModifier.size(16.dp),
                )
            }
        }

        // Bottom: repo name + owner/forks caption
        Text(
            text = repo.name,
            maxLines = 1,
            style = TextStyle(
                color = palette.primaryInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = "${repo.owner} · $forksText",
            maxLines = 1,
            style = TextStyle(
                color = palette.mutedInk,
                fontSize = 11.sp,
            ),
        )
    }
}

@Composable
private fun RunnerUpRepoRow(
    context: Context,
    repo: RepoSummary,
    palette: LitHubWidgetPalette,
) {
    val openRepo = actionStartActivity(
        githubUrlIntent(context, "https://github.com/${repo.fullName}"),
    )
    val langColor = languageDotColor(repo, palette)

    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .clickable(openRepo),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = repo.name,
            maxLines = 1,
            style = TextStyle(
                color = palette.primaryInk,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
        Spacer(modifier = GlanceModifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = GlanceModifier
                    .size(7.dp)
                    .cornerRadius(3.5.dp)
                    .background(langColor),
            ) {}
            Spacer(modifier = GlanceModifier.width(5.dp))
            if (repo.primaryLanguage.isNotBlank()) {
                Text(
                    text = repo.primaryLanguage,
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.mutedInk,
                        fontSize = 11.sp,
                    ),
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
            }
            Image(
                provider = ImageProvider(R.drawable.ic_widget_star),
                contentDescription = null,
                colorFilter = ColorFilter.tint(palette.amber),
                modifier = GlanceModifier.size(11.dp),
            )
            Spacer(modifier = GlanceModifier.width(2.dp))
            Text(
                text = LitHubWidgetLogic.formatCompactCount(repo.starsCount),
                maxLines = 1,
                style = TextStyle(
                    color = palette.mutedInk,
                    fontSize = 11.sp,
                ),
            )
        }
    }
}

private fun languageDotColor(repo: RepoSummary, palette: LitHubWidgetPalette): ColorProvider {
    return if (repo.languageColorHex != 0L) {
        ColorProvider(Color(repo.languageColorHex))
    } else {
        palette.mutedInk
    }
}

class RepoSpotlightWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RepoSpotlightWidget()
}
