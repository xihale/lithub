package com.lithub.android.widget

import com.lithub.android.core.database.ContributionCalendarCacheCodec
import com.lithub.android.core.database.ContributionCalendarCacheEntry
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.profile.settings.resolveWidgetRefreshFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.system.measureTimeMillis

class LitHubWidgetLogicTest {
    @Test
    fun computeContributionStats_activeStreakEndingToday() {
        val calendar =
            ContributionCalendar(
                totalContributions = 42,
                weeks =
                    listOf(
                        listOf(
                            ContributionDay("2026-04-10", count = 0, level = 0),
                            ContributionDay("2026-04-11", count = 2, level = 1),
                            ContributionDay("2026-04-12", count = 5, level = 2),
                            ContributionDay("2026-04-13", count = 1, level = 1),
                            ContributionDay("2026-04-14", count = 4, level = 2),
                        ),
                    ),
            )

        val stats =
            LitHubWidgetLogic.computeContributionStats(
                calendar = calendar,
                todayIsoDate = "2026-04-14",
            )

        assertEquals(42, stats.totalContributions)
        assertEquals(4, stats.currentStreak)
        assertEquals(4, stats.todayCount)
        assertEquals(1, stats.recentWeeks.size)
    }

    @Test
    fun computeContributionStats_streakEndingYesterdayWhenTodayIsZero() {
        val calendar =
            ContributionCalendar(
                totalContributions = 18,
                weeks =
                    listOf(
                        listOf(
                            ContributionDay("2026-04-10", count = 0, level = 0),
                            ContributionDay("2026-04-11", count = 3, level = 1),
                            ContributionDay("2026-04-12", count = 6, level = 2),
                            ContributionDay("2026-04-13", count = 2, level = 1),
                            ContributionDay("2026-04-14", count = 0, level = 0),
                        ),
                    ),
            )

        val stats =
            LitHubWidgetLogic.computeContributionStats(
                calendar = calendar,
                todayIsoDate = "2026-04-14",
            )

        assertEquals(18, stats.totalContributions)
        assertEquals(3, stats.currentStreak)
        assertEquals(0, stats.todayCount)
    }

    @Test
    fun computeContributionStats_brokenStreakReturnsZero() {
        val calendar =
            ContributionCalendar(
                totalContributions = 10,
                weeks =
                    listOf(
                        listOf(
                            ContributionDay("2026-04-11", count = 4, level = 2),
                            ContributionDay("2026-04-12", count = 6, level = 3),
                            ContributionDay("2026-04-13", count = 0, level = 0),
                            ContributionDay("2026-04-14", count = 0, level = 0),
                        ),
                    ),
            )

        val stats =
            LitHubWidgetLogic.computeContributionStats(
                calendar = calendar,
                todayIsoDate = "2026-04-14",
            )

        assertEquals(0, stats.currentStreak)
        assertEquals(0, stats.todayCount)
    }

    @Test
    fun computeContributionStats_emptyCalendar() {
        val stats =
            LitHubWidgetLogic.computeContributionStats(
                calendar = ContributionCalendar(),
                todayIsoDate = "2026-04-14",
            )

        assertEquals(0, stats.totalContributions)
        assertEquals(0, stats.currentStreak)
        assertEquals(0, stats.todayCount)
        assertTrue(stats.recentWeeks.isEmpty())
    }

    @Test
    fun extractLastSevenDays_returnsExactSevenDaysEndingTodayWithPadding() {
        val calendar =
            ContributionCalendar(
                totalContributions = 25,
                weeks =
                    listOf(
                        listOf(
                            ContributionDay("2026-04-09", count = 3, level = 1),
                            ContributionDay("2026-04-11", count = 7, level = 3),
                            ContributionDay("2026-04-14", count = 5, level = 2),
                        ),
                    ),
            )

        val days =
            LitHubWidgetLogic.extractLastSevenDays(
                calendar = calendar,
                todayIsoDate = "2026-04-14",
            )

        assertEquals(7, days.size)
        assertEquals(
            listOf(
                "2026-04-08",
                "2026-04-09",
                "2026-04-10",
                "2026-04-11",
                "2026-04-12",
                "2026-04-13",
                "2026-04-14",
            ),
            days.map { it.date },
        )
        assertEquals(listOf(0, 3, 0, 7, 0, 0, 5), days.map { it.count })
        assertEquals(listOf(0, 1, 0, 3, 0, 0, 2), days.map { it.level })
    }

    @Test
    fun extractLastSevenDays_emptyCalendarPadsZeros() {
        val days =
            LitHubWidgetLogic.extractLastSevenDays(
                calendar = ContributionCalendar(),
                todayIsoDate = "2026-04-14",
            )

        assertEquals(7, days.size)
        assertEquals("2026-04-08", days.first().date)
        assertEquals("2026-04-14", days.last().date)
        assertTrue(days.all { it.count == 0 && it.level == 0 })
    }

    @Test
    fun selectDisplayRepos_prioritizesPinnedDeduplicatesAndFallsBackByStars() {
        val pinnedA = fakeRepo(owner = "octo", name = "alpha", stars = 12, isPinned = true)
        val pinnedB = fakeRepo(owner = "octo", name = "beta", stars = 5, isPinned = true)
        val dupAlpha = fakeRepo(owner = "Octo", name = "Alpha", stars = 999, isPinned = false)
        val highStar = fakeRepo(owner = "octo", name = "gamma", stars = 250)
        val midStar = fakeRepo(owner = "octo", name = "delta", stars = 80)
        val lowStar = fakeRepo(owner = "octo", name = "epsilon", stars = 3)

        val selected =
            LitHubWidgetLogic.selectDisplayRepos(
                pinned = listOf(pinnedA, pinnedB),
                all = listOf(lowStar, dupAlpha, midStar, highStar),
                limit = 4,
            )

        assertEquals(
            listOf("octo/alpha", "octo/beta", "octo/gamma", "octo/delta"),
            selected.map { it.fullName },
        )
    }

    @Test
    fun selectDisplayRepos_respectsZeroLimit() {
        val selected =
            LitHubWidgetLogic.selectDisplayRepos(
                pinned = listOf(fakeRepo("octo", "alpha", 10, isPinned = true)),
                all = listOf(fakeRepo("octo", "beta", 50)),
                limit = 0,
            )
        assertTrue(selected.isEmpty())
    }

    @Test
    fun pickSpotlightRepos_wrapsIndexAndReturnsUpToTwoRunnerUps() {
        val pinnedA = fakeRepo("octo", "alpha", stars = 10, isPinned = true)
        val highStar = fakeRepo("octo", "gamma", stars = 250)
        val midStar = fakeRepo("octo", "delta", stars = 80)
        val lowStar = fakeRepo("octo", "epsilon", stars = 3)
        val dupAlpha = fakeRepo("Octo", "Alpha", stars = 999)

        // Ordered candidates: [alpha, gamma, delta, epsilon]
        val (primary0, runners0) =
            LitHubWidgetLogic.pickSpotlightRepos(
                pinned = listOf(pinnedA),
                all = listOf(lowStar, dupAlpha, midStar, highStar),
                selectedIndex = 0,
            )
        assertEquals("octo/alpha", primary0?.fullName)
        assertEquals(listOf("octo/gamma", "octo/delta"), runners0.map { it.fullName })

        // Wrapping index 6 mod 4 == 2 (delta)
        val (primaryWrap, runnersWrap) =
            LitHubWidgetLogic.pickSpotlightRepos(
                pinned = listOf(pinnedA),
                all = listOf(lowStar, dupAlpha, midStar, highStar),
                selectedIndex = 6,
            )
        assertEquals("octo/delta", primaryWrap?.fullName)
        assertEquals(listOf("octo/epsilon", "octo/alpha"), runnersWrap.map { it.fullName })

        // Negative index -1 mod 4 == 3 (epsilon)
        val (primaryNeg, runnersNeg) =
            LitHubWidgetLogic.pickSpotlightRepos(
                pinned = listOf(pinnedA),
                all = listOf(lowStar, dupAlpha, midStar, highStar),
                selectedIndex = -1,
            )
        assertEquals("octo/epsilon", primaryNeg?.fullName)
        assertEquals(listOf("octo/alpha", "octo/gamma"), runnersNeg.map { it.fullName })
    }

    @Test
    fun pickSpotlightRepos_handlesEmptyAndSingleRepo() {
        val (emptyPrimary, emptyRunners) =
            LitHubWidgetLogic.pickSpotlightRepos(
                pinned = emptyList(),
                all = emptyList(),
                selectedIndex = 3,
            )
        assertNull(emptyPrimary)
        assertTrue(emptyRunners.isEmpty())

        val solo = fakeRepo("octo", "solo", stars = 42, isPinned = true)
        val (soloPrimary, soloRunners) =
            LitHubWidgetLogic.pickSpotlightRepos(
                pinned = listOf(solo),
                all = listOf(solo),
                selectedIndex = 5,
            )
        assertEquals("octo/solo", soloPrimary?.fullName)
        assertTrue(soloRunners.isEmpty())
    }

    @Test
    fun contributionCacheCodec_roundTripsMultiWeekCalendar() {
        val original =
            ContributionCalendar(
                totalContributions = 128,
                weeks =
                    listOf(
                        listOf(
                            ContributionDay("2026-04-05", count = 0, level = 0),
                            ContributionDay("2026-04-06", count = 3, level = 1),
                            ContributionDay("2026-04-07", count = 9, level = 3),
                        ),
                        listOf(
                            ContributionDay("2026-04-12", count = 1, level = 1),
                            ContributionDay("2026-04-13", count = 12, level = 4),
                        ),
                    ),
            )

        val accountKey = "github.com/octocat"
        val updatedAtEpochMs = 1_700_000_000_000L
        val encoded =
            ContributionCalendarCacheCodec.encodeEntry(
                accountKey = accountKey,
                calendar = original,
                updatedAtEpochMs = updatedAtEpochMs,
            )
        val decoded = ContributionCalendarCacheCodec.decodeEntry(encoded, "github.com/OctoCat")

        assertNotNull(decoded)
        assertEquals(accountKey, decoded!!.accountKey)
        assertEquals(updatedAtEpochMs, decoded.updatedAtEpochMs)
        assertEquals(original, decoded.calendar)
        assertNull(ContributionCalendarCacheCodec.decodeEntry(encoded, "github.com/otheruser"))
    }

    @Test
    fun contributionCacheCodec_handlesEmptyAndMalformedInputs() {
        val accountKey = "github.com/octocat"
        val updatedAtEpochMs = 1_700_000_000_000L
        val empty = ContributionCalendar(totalContributions = 0, weeks = emptyList())
        val encoded =
            ContributionCalendarCacheCodec.encodeEntry(
                accountKey = accountKey,
                calendar = empty,
                updatedAtEpochMs = updatedAtEpochMs,
            )
        val decoded = ContributionCalendarCacheCodec.decodeEntry(encoded, accountKey)
        assertNotNull(decoded)
        assertEquals(empty, decoded!!.calendar)
        assertEquals(updatedAtEpochMs, decoded.updatedAtEpochMs)

        assertNull(ContributionCalendarCacheCodec.decodeEntry(null, accountKey))
        assertNull(ContributionCalendarCacheCodec.decodeEntry("", accountKey))
        assertNull(ContributionCalendarCacheCodec.decodeEntry("corrupted_no_pipes", accountKey))
        assertNull(
            ContributionCalendarCacheCodec.decodeEntry(
                "v2|$accountKey|notalong|0|2026-04-14:1:1",
                accountKey,
            ),
        )
        assertNull(
            ContributionCalendarCacheCodec.decodeEntry(
                "v2|$accountKey|$updatedAtEpochMs|notanint|2026-04-14:1:1",
                accountKey,
            ),
        )
        assertNull(ContributionCalendarCacheCodec.decodeEntry("octocat|1|2026-04-14:1:1", accountKey))
    }

    @Test
    fun formatCompactCount_formatsRangesCleanly() {
        assertEquals("0", LitHubWidgetLogic.formatCompactCount(0))
        assertEquals("999", LitHubWidgetLogic.formatCompactCount(999))
        assertEquals("1k", LitHubWidgetLogic.formatCompactCount(1_000))
        assertEquals("1.5k", LitHubWidgetLogic.formatCompactCount(1_500))
        assertEquals("12k", LitHubWidgetLogic.formatCompactCount(12_500))
        assertEquals("1.2M", LitHubWidgetLogic.formatCompactCount(1_200_000))
    }

    @Test
    fun formatNumberWithCommas_formatsThousandsCleanly() {
        assertEquals("0", LitHubWidgetLogic.formatNumberWithCommas(-5))
        assertEquals("0", LitHubWidgetLogic.formatNumberWithCommas(0))
        assertEquals("42", LitHubWidgetLogic.formatNumberWithCommas(42))
        assertEquals("1,284", LitHubWidgetLogic.formatNumberWithCommas(1_284))
        assertEquals("12,345", LitHubWidgetLogic.formatNumberWithCommas(12_345))
    }

    @Test
    fun formatRelativeTime_localizesEnglishToChineseCleanly() {
        assertEquals("刚刚", LitHubWidgetLogic.formatRelativeTime("just now", isChinese = true))
        assertEquals("12分钟前", LitHubWidgetLogic.formatRelativeTime("12m ago", isChinese = true))
        assertEquals("1小时前", LitHubWidgetLogic.formatRelativeTime("1h ago", isChinese = true))
        assertEquals("3天前", LitHubWidgetLogic.formatRelativeTime("3d ago", isChinese = true))
        assertEquals("2周前", LitHubWidgetLogic.formatRelativeTime("2w", isChinese = true))
        assertEquals("1h ago", LitHubWidgetLogic.formatRelativeTime("1h ago", isChinese = false))
    }

    @Test
    fun normalizeOwnerRepo_and_isValidOwnerRepo_acceptsValidNamesAndGithubUrls() {
        assertEquals("torvalds/linux", LitHubWidgetLogic.normalizeOwnerRepo("torvalds/linux"))
        assertEquals("torvalds/linux", LitHubWidgetLogic.normalizeOwnerRepo("  torvalds/linux  "))
        assertEquals("xihale/lithub", LitHubWidgetLogic.normalizeOwnerRepo("https://github.com/xihale/lithub"))
        assertEquals("xihale/lithub", LitHubWidgetLogic.normalizeOwnerRepo("http://www.github.com/xihale/lithub.git/"))
        assertEquals("xihale/lithub", LitHubWidgetLogic.normalizeOwnerRepo("github.com/xihale/lithub?tab=readme#top"))
        assertEquals("org-1/.github", LitHubWidgetLogic.normalizeOwnerRepo("org-1/.github"))
        assertTrue(LitHubWidgetLogic.isValidOwnerRepo("https://github.com/kotlin/kotlinx.coroutines"))
        assertTrue(isValidOwnerRepo("owner/repo_name-2.0"))
    }

    @Test
    fun normalizeOwnerRepo_and_isValidOwnerRepo_rejectsInvalidInputs() {
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo(""))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("   "))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("onlyowner"))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("owner/repo/issues/1"))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("https://github.com/owner/repo/tree/main"))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("https://gitlab.com/owner/repo"))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("owner/repo..bad"))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("owner/repo."))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("owner/."))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("owner/.."))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("-badowner/repo"))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("bad--owner/repo"))
        assertNull(LitHubWidgetLogic.normalizeOwnerRepo("own er/repo"))
        assertFalse(isValidOwnerRepo("owner/repo."))
        assertFalse(LitHubWidgetLogic.isValidOwnerRepo("https://example.com/a/b"))
    }

    @Test
    fun resolveConfiguredRepo_prefersPinnedCaseInsensitivelyAndReturnsNullWhenMissing() {
        val pinnedAlpha = fakeRepo("Octo", "Alpha", stars = 100, isPinned = true)
        val cachedAlpha = fakeRepo("octo", "alpha", stars = 50, isPinned = false)
        val cachedBeta = fakeRepo("lithub", "android", stars = 240, isPinned = false)

        val matchedPinned =
            LitHubWidgetLogic.resolveConfiguredRepo(
                configuredRepoFullName = "https://github.com/octo/alpha.git",
                pinned = listOf(pinnedAlpha),
                all = listOf(cachedAlpha, cachedBeta),
            )
        assertEquals(pinnedAlpha, matchedPinned)

        val matchedCached =
            LitHubWidgetLogic.resolveConfiguredRepo(
                configuredRepoFullName = "LITHUB/ANDROID",
                pinned = listOf(pinnedAlpha),
                all = listOf(cachedAlpha, cachedBeta),
            )
        assertEquals(cachedBeta, matchedCached)

        assertNull(
            LitHubWidgetLogic.resolveConfiguredRepo(
                configuredRepoFullName = "unknown/missing",
                pinned = listOf(pinnedAlpha),
                all = listOf(cachedBeta),
            ),
        )
        assertNull(
            LitHubWidgetLogic.resolveConfiguredRepo(
                configuredRepoFullName = "invalid-input",
                pinned = listOf(pinnedAlpha),
                all = listOf(cachedBeta),
            ),
        )
    }

    @Test
    fun formatTrackedHeaderLabel_formatsFilterKindAndRepoCountCleanly() {
        assertEquals(
            "Assigned · All",
            LitHubWidgetLogic.formatTrackedHeaderLabel("Assigned", "All", watchedReposCount = 0),
        )
        assertEquals(
            "Review · PRs",
            LitHubWidgetLogic.formatTrackedHeaderLabel("Review", "PRs"),
        )
        assertEquals(
            "Maintained · Issues (3)",
            LitHubWidgetLogic.formatTrackedHeaderLabel("Maintained", "Issues", watchedReposCount = 3),
        )
        assertEquals(
            "维护项目",
            LitHubWidgetLogic.formatTrackedHeaderLabel("维护项目", null, watchedReposCount = 0),
        )
        assertEquals(
            "维护项目 (2)",
            LitHubWidgetLogic.formatTrackedHeaderLabel("维护项目", "", watchedReposCount = 2),
        )
    }

    @Test
    fun loadContributionCalendarSnapshot_freshCacheHitSkipsNetworkFetch() =
        runBlocking {
            val nowMs = 1_700_000_000_000L
            val cachedCalendar = sampleCalendar(total = 42, date = "2026-04-14", count = 4)
            var fetchCalls = 0
            var saveCalls = 0

            val snapshot =
                loadContributionCalendarSnapshot(
                    readThemeMode = { ThemeMode.DARK },
                    readUserLogin = { "octocat" },
                    resolveAccountKey = { "github.com:octocat" },
                    readCachedEntry = {
                        ContributionCalendarCacheEntry(
                            accountKey = "github.com:octocat",
                            updatedAtEpochMs = nowMs - 5_000L,
                            calendar = cachedCalendar,
                        )
                    },
                    fetchCalendar = {
                        fetchCalls += 1
                        Result.success(sampleCalendar(total = 99, date = "2026-04-14", count = 9))
                    },
                    saveCachedEntry = { _, _ -> saveCalls += 1 },
                    nowMs = nowMs,
                )

            assertTrue(snapshot.isSignedIn)
            assertFalse(snapshot.loadError)
            assertEquals("octocat", snapshot.userLogin)
            assertEquals(ThemeMode.DARK, snapshot.themeMode)
            assertEquals(cachedCalendar, snapshot.calendar)
            assertEquals(0, fetchCalls)
            assertEquals(0, saveCalls)
        }

    @Test
    fun loadContributionCalendarSnapshot_staleCacheRefreshesAndWritesCache() =
        runBlocking {
            val nowMs = 1_700_000_000_000L
            val staleCalendar = sampleCalendar(total = 10, date = "2026-04-13", count = 1)
            val freshCalendar = sampleCalendar(total = 55, date = "2026-04-14", count = 5)
            var fetchCalls = 0
            var savedKey: String? = null
            var savedCalendar: ContributionCalendar? = null

            val snapshot =
                loadContributionCalendarSnapshot(
                    readThemeMode = { ThemeMode.LIGHT },
                    readUserLogin = { "octocat" },
                    resolveAccountKey = { "github.com:octocat" },
                    readCachedEntry = {
                        ContributionCalendarCacheEntry(
                            accountKey = "github.com:octocat",
                            updatedAtEpochMs = nowMs - ContributionCalendarCacheEntry.DEFAULT_TTL_MS - 1_000L,
                            calendar = staleCalendar,
                        )
                    },
                    fetchCalendar = {
                        fetchCalls += 1
                        Result.success(freshCalendar)
                    },
                    saveCachedEntry = { key, calendar ->
                        savedKey = key
                        savedCalendar = calendar
                    },
                    nowMs = nowMs,
                )

            assertTrue(snapshot.isSignedIn)
            assertFalse(snapshot.loadError)
            assertEquals("octocat", snapshot.userLogin)
            assertEquals(ThemeMode.LIGHT, snapshot.themeMode)
            assertEquals(freshCalendar, snapshot.calendar)
            assertEquals(1, fetchCalls)
            assertEquals("github.com:octocat", savedKey)
            assertEquals(freshCalendar, savedCalendar)
        }

    @Test
    fun loadContributionCalendarSnapshot_networkFailureFallsBackToStaleCache() =
        runBlocking {
            val nowMs = 1_700_000_000_000L
            val staleCalendar = sampleCalendar(total = 25, date = "2026-04-13", count = 3)
            var saveCalls = 0

            val snapshot =
                loadContributionCalendarSnapshot(
                    readThemeMode = { ThemeMode.SYSTEM },
                    readUserLogin = { "octocat" },
                    resolveAccountKey = { "github.com:octocat" },
                    readCachedEntry = {
                        ContributionCalendarCacheEntry(
                            accountKey = "github.com:octocat",
                            updatedAtEpochMs = nowMs - ContributionCalendarCacheEntry.DEFAULT_TTL_MS - 5_000L,
                            calendar = staleCalendar,
                        )
                    },
                    fetchCalendar = { Result.failure(IllegalStateException("network down")) },
                    saveCachedEntry = { _, _ -> saveCalls += 1 },
                    nowMs = nowMs,
                )

            assertTrue(snapshot.isSignedIn)
            assertFalse(snapshot.loadError)
            assertEquals("octocat", snapshot.userLogin)
            assertEquals(staleCalendar, snapshot.calendar)
            assertEquals(0, saveCalls)
        }

    @Test
    fun loadContributionCalendarSnapshot_networkFailureWithoutCacheSetsLoadError() =
        runBlocking {
            val snapshot =
                loadContributionCalendarSnapshot(
                    readThemeMode = { ThemeMode.DARK },
                    readUserLogin = { "octocat" },
                    resolveAccountKey = { "github.com:octocat" },
                    readCachedEntry = { null },
                    fetchCalendar = { Result.failure(IllegalStateException("network down")) },
                    saveCachedEntry = { _, _ -> fail("should not save on failure") },
                )

            assertTrue(snapshot.isSignedIn)
            assertTrue(snapshot.loadError)
            assertEquals("octocat", snapshot.userLogin)
            assertEquals(ThemeMode.DARK, snapshot.themeMode)
            assertTrue(snapshot.calendar.isEmpty)
        }

    @Test
    fun loadContributionCalendarSnapshot_signedOutSkipsCacheAndNetwork() =
        runBlocking {
            var accountKeyCalls = 0
            var cacheReadCalls = 0
            var fetchCalls = 0

            val snapshot =
                loadContributionCalendarSnapshot(
                    readThemeMode = { ThemeMode.LIGHT },
                    readUserLogin = { "   " },
                    resolveAccountKey = {
                        accountKeyCalls += 1
                        "github.com:$it"
                    },
                    readCachedEntry = {
                        cacheReadCalls += 1
                        null
                    },
                    fetchCalendar = {
                        fetchCalls += 1
                        Result.success(ContributionCalendar())
                    },
                    saveCachedEntry = { _, _ -> fail("should not save when signed out") },
                )

            assertFalse(snapshot.isSignedIn)
            assertFalse(snapshot.loadError)
            assertEquals("", snapshot.userLogin)
            assertEquals(ThemeMode.LIGHT, snapshot.themeMode)
            assertTrue(snapshot.calendar.isEmpty)
            assertEquals(0, accountKeyCalls)
            assertEquals(0, cacheReadCalls)
            assertEquals(0, fetchCalls)
        }

    @Test
    fun loadContributionCalendarSnapshot_propagatesCancellationException() =
        runBlocking {
            try {
                loadContributionCalendarSnapshot(
                    readThemeMode = { ThemeMode.SYSTEM },
                    readUserLogin = { "octocat" },
                    resolveAccountKey = { "github.com:octocat" },
                    readCachedEntry = { null },
                    fetchCalendar = { throw CancellationException("cancelled") },
                    saveCachedEntry = { _, _ -> },
                )
                fail("Expected CancellationException to propagate")
            } catch (expected: CancellationException) {
                assertEquals("cancelled", expected.message)
            }
        }

    private fun sampleCalendar(
        total: Int,
        date: String,
        count: Int,
    ): ContributionCalendar =
        ContributionCalendar(
            totalContributions = total,
            weeks =
                listOf(
                    listOf(ContributionDay(date = date, count = count, level = 2)),
                ),
        )

    @Test
    fun resolvePinnedRepos_preservesPinnedIdOrderAndMarksPinned() {
        val alpha = fakeRepo("xihale", "alpha", stars = 100, isPinned = false)
        val beta = fakeRepo("xihale", "beta", stars = 50, isPinned = false)
        val gamma = fakeRepo("xihale", "gamma", stars = 10, isPinned = false)

        val resolved =
            LitHubWidgetLogic.resolvePinnedRepos(
                all = listOf(alpha, beta, gamma),
                pinnedIds = listOf("xihale/gamma", "missing/id", "xihale/alpha"),
            )

        assertEquals(listOf("xihale/gamma", "xihale/alpha"), resolved.map { it.id })
        assertTrue(resolved.all { it.isPinned })
        assertTrue(LitHubWidgetLogic.resolvePinnedRepos(listOf(alpha), emptyList()).isEmpty())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun refreshAllWidgets_overlapsRefreshAllAndCalendarFetch_andUpdatesWidgetsAfterCacheWrite() =
        runTest {
            val events = mutableListOf<String>()
            val calendar = sampleCalendar(total = 99, date = "2026-12-22", count = 4)
            val startTime = currentTime

            refreshAllWidgets(
                readCachedUserLogin = { "octocat" },
                refreshAll = {
                    delay(300L)
                    events += "refreshAll"
                    Result.success(Unit)
                },
                resolveAccountKey = { login -> "github.com:$login" },
                fetchForceRefreshedCalendar = {
                    delay(250L)
                    events += "calendarFetched"
                    Result.success(calendar)
                },
                saveCachedCalendar = { accountKey, saved ->
                    assertEquals("github.com:octocat", accountKey)
                    assertEquals(calendar, saved)
                    events += "calendarSaved"
                },
                updateWidgets = {
                    events += "widgetsUpdated"
                },
            )

            val elapsed = currentTime - startTime
            assertEquals(listOf("calendarFetched", "calendarSaved", "refreshAll", "widgetsUpdated"), events)
            assertTrue(
                "Expected parallel widget refresh elapsed ($elapsed ms) to be " +
                    "strictly less than sequential sum (550 ms)",
                elapsed < 550L,
            )
            assertEquals(300L, elapsed)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun refreshAllWidgets_fetchesCalendarAfterRefreshAll_whenNoCachedUserExistedInitially() =
        runTest {
            var cachedLogin: String? = null
            val events = mutableListOf<String>()
            val calendar = sampleCalendar(total = 15, date = "2026-12-22", count = 2)

            refreshAllWidgets(
                readCachedUserLogin = { cachedLogin },
                refreshAll = {
                    delay(150L)
                    cachedLogin = "octocat"
                    events += "refreshAll"
                    Result.success(Unit)
                },
                resolveAccountKey = { login -> "github.com:$login" },
                fetchForceRefreshedCalendar = { login ->
                    assertEquals("octocat", login)
                    delay(100L)
                    events += "calendarFetched"
                    Result.success(calendar)
                },
                saveCachedCalendar = { _, _ ->
                    events += "calendarSaved"
                },
                updateWidgets = {
                    events += "widgetsUpdated"
                },
            )

            assertEquals(listOf("refreshAll", "calendarFetched", "calendarSaved", "widgetsUpdated"), events)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun updateAllWidgetsConcurrently_runsAllFiveWidgetsInParallel_andIsolatesFailures() =
        runTest {
            val completed = mutableListOf<Int>()
            val startTime = currentTime

            val result =
                LitHubWidgetUpdater.updateAllWidgetsConcurrently(
                    updaters =
                        listOf(
                            {
                                delay(200L)
                                completed += 1
                            },
                            {
                                delay(100L)
                                error("widget 2 failed")
                            },
                            {
                                delay(200L)
                                completed += 3
                            },
                            {
                                delay(200L)
                                completed += 4
                            },
                            {
                                delay(200L)
                                completed += 5
                            },
                        ),
                    dispatcher = StandardTestDispatcher(testScheduler),
                )

            val elapsed = currentTime - startTime
            assertEquals(listOf(1, 3, 4, 5), completed.sorted())
            assertEquals(WidgetRefreshResult(succeeded = 4, failed = 1), result)
            assertTrue(result.isPartialFailure)
            assertFalse(result.isFullSuccess)
            assertTrue(
                "Expected concurrent widget update elapsed ($elapsed ms) to be " +
                    "strictly less than sequential sum (900 ms)",
                elapsed < 900L,
            )
            assertEquals(200L, elapsed)
        }

    @Test
    fun updateAllWidgetsConcurrently_reportsFullSuccessAndTotalFailure() =
        runTest {
            val testDispatcher = StandardTestDispatcher(testScheduler)
            val fullSuccess =
                LitHubWidgetUpdater.updateAllWidgetsConcurrently(
                    updaters =
                        listOf(
                            {},
                            {},
                            {},
                        ),
                    dispatcher = testDispatcher,
                )
            assertEquals(WidgetRefreshResult(succeeded = 3, failed = 0), fullSuccess)
            assertTrue(fullSuccess.isFullSuccess)
            assertFalse(fullSuccess.isPartialFailure)

            val totalFailure =
                LitHubWidgetUpdater.updateAllWidgetsConcurrently(
                    updaters =
                        listOf(
                            { throw IllegalStateException("boom 1") },
                            { throw IllegalArgumentException("boom 2") },
                        ),
                    dispatcher = testDispatcher,
                )
            assertEquals(WidgetRefreshResult(succeeded = 0, failed = 2), totalFailure)
            assertFalse(totalFailure.isFullSuccess)
            assertFalse(totalFailure.isPartialFailure)
        }

    @Test
    fun resolveWidgetRefreshFeedback_matchesResultStatus() {
        assertEquals(
            "All refreshed",
            resolveWidgetRefreshFeedback(
                result = WidgetRefreshResult(succeeded = 5, failed = 0),
                allRefreshedMessage = "All refreshed",
                partialFailureFormatter = { ok, fail -> "$ok ok, $fail failed" },
                totalFailureMessage = "Failed",
            ),
        )
        assertEquals(
            "3 ok, 2 failed",
            resolveWidgetRefreshFeedback(
                result = WidgetRefreshResult(succeeded = 3, failed = 2),
                allRefreshedMessage = "All refreshed",
                partialFailureFormatter = { ok, fail -> "$ok ok, $fail failed" },
                totalFailureMessage = "Failed",
            ),
        )
        assertEquals(
            "Failed",
            resolveWidgetRefreshFeedback(
                result = WidgetRefreshResult(succeeded = 0, failed = 5),
                allRefreshedMessage = "All refreshed",
                partialFailureFormatter = { ok, fail -> "$ok ok, $fail failed" },
                totalFailureMessage = "Failed",
            ),
        )
    }

    @Test
    fun resolveSpotlightRepoInputState_autoCommitsValidInputsAndBlocksInvalidText() {
        val blank = resolveSpotlightRepoInputState("   ")
        assertTrue(blank.isBlank)
        assertFalse(blank.isInvalid)
        assertTrue(blank.canSave)
        assertNull(blank.normalizedRepo)

        val ownerRepo = resolveSpotlightRepoInputState("xihale/lithub")
        assertFalse(ownerRepo.isBlank)
        assertFalse(ownerRepo.isInvalid)
        assertTrue(ownerRepo.canSave)
        assertEquals("xihale/lithub", ownerRepo.normalizedRepo)

        val githubUrl = resolveSpotlightRepoInputState("https://github.com/xihale/lithub.git")
        assertFalse(githubUrl.isBlank)
        assertFalse(githubUrl.isInvalid)
        assertTrue(githubUrl.canSave)
        assertEquals("xihale/lithub", githubUrl.normalizedRepo)

        val invalid = resolveSpotlightRepoInputState("not-a-valid-repo")
        assertFalse(invalid.isBlank)
        assertTrue(invalid.isInvalid)
        assertFalse(invalid.canSave)
        assertNull(invalid.normalizedRepo)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun updateAllWidgetsConcurrently_propagatesCancellationException() =
        runTest {
            var reachedAfterUpdate = false
            var caughtCancellation: CancellationException? = null
            val job =
                launch {
                    try {
                        LitHubWidgetUpdater.updateAllWidgetsConcurrently(
                            updaters =
                                listOf(
                                    { delay(500L) },
                                    { delay(500L) },
                                ),
                            dispatcher = StandardTestDispatcher(testScheduler),
                        )
                        reachedAfterUpdate = true
                    } catch (ce: CancellationException) {
                        caughtCancellation = ce
                        throw ce
                    }
                }
            runCurrent()
            job.cancel(CancellationException("widget update cancelled"))
            advanceUntilIdle()

            assertFalse("Cancelled updateAllWidgetsConcurrently must not complete normally", reachedAfterUpdate)
            assertNotNull("Expected CancellationException to propagate", caughtCancellation)
        }

    @Test
    fun updateAllWidgetsConcurrently_executesUpdatersOnInjectedBackgroundDispatcher() {
        val callerExecutor =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "test-caller-thread")
            }
        val backgroundExecutor =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "test-widget-io-thread")
            }
        val callerDispatcher = callerExecutor.asCoroutineDispatcher()
        val backgroundDispatcher = backgroundExecutor.asCoroutineDispatcher()
        try {
            runBlocking(callerDispatcher) {
                val callerThread = Thread.currentThread()
                val observedThreads = CopyOnWriteArrayList<Thread>()

                val result =
                    LitHubWidgetUpdater.updateAllWidgetsConcurrently(
                        updaters = List(5) { { observedThreads += Thread.currentThread() } },
                        dispatcher = backgroundDispatcher,
                    )

                assertEquals(WidgetRefreshResult(succeeded = 5, failed = 0), result)
                assertEquals(5, observedThreads.size)
                observedThreads.forEach { thread ->
                    assertNotEquals(
                        "Widget updater must execute on background dispatcher, not caller thread",
                        callerThread,
                        thread,
                    )
                    assertTrue(
                        "Expected updater thread to be test-widget-io-thread, was ${thread.name}",
                        thread.name.startsWith("test-widget-io-thread"),
                    )
                }
            }
        } finally {
            backgroundDispatcher.close()
            callerDispatcher.close()
            backgroundExecutor.shutdownNow()
            callerExecutor.shutdownNow()
        }
    }

    @Test
    fun updateAllWidgetsConcurrently_switchesOffCallerThreadByDefault_andDoesNotBlockCallerDispatcher() {
        val callerExecutor = Executors.newSingleThreadExecutor { Thread(it, "test-main-caller") }
        val callerDispatcher = callerExecutor.asCoroutineDispatcher()
        try {
            runBlocking(callerDispatcher) {
                val callerThread = Thread.currentThread()
                val executionThreads = CopyOnWriteArrayList<Thread>()
                val releaseWidgets = CountDownLatch(1)
                val updaters: List<suspend () -> Unit> =
                    List(5) { index ->
                        {
                            executionThreads += Thread.currentThread()
                            if (index == 0) releaseWidgets.await(2, TimeUnit.SECONDS)
                            Thread.sleep(60L)
                        }
                    }

                val refreshDeferred = async { LitHubWidgetUpdater.updateAllWidgetsConcurrently(updaters) }
                // Yield once so refreshDeferred enters updateAllWidgetsConcurrently before UI work is scheduled.
                yield()

                var uiWorkThread: Thread? = null
                var uiWorkRanWhileWidgetsInFlight = false
                val callerWallTimeMs =
                    measureTimeMillis {
                        launch {
                            uiWorkThread = Thread.currentThread()
                            uiWorkRanWhileWidgetsInFlight = !refreshDeferred.isCompleted
                            releaseWidgets.countDown()
                        }.join()
                    }

                val result = refreshDeferred.await()
                assertEquals(WidgetRefreshResult(succeeded = 5, failed = 0), result)
                assertEquals(callerThread, uiWorkThread)
                assertTrue(
                    "Expected widgets to run off caller thread (callerWallTimeMs=$callerWallTimeMs)",
                    uiWorkRanWhileWidgetsInFlight,
                )
                assertTrue(
                    "Expected caller wall time ($callerWallTimeMs ms) to stay below simulated blocking duration",
                    callerWallTimeMs < 50L,
                )
                assertEquals(5, executionThreads.size)
                executionThreads.forEach { thread ->
                    assertNotEquals("Widget updater must not execute on caller thread", callerThread, thread)
                }
            }
        } finally {
            callerDispatcher.close()
            callerExecutor.shutdownNow()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun refreshAllWidgets_propagatesCancellationWithoutUpdatingWidgets() =
        runTest {
            var widgetsUpdated = false
            var caughtCancellation: CancellationException? = null
            val job =
                launch {
                    try {
                        refreshAllWidgets(
                            readCachedUserLogin = { "octocat" },
                            refreshAll = {
                                delay(500L)
                                Result.success(Unit)
                            },
                            resolveAccountKey = { "github.com:octocat" },
                            fetchForceRefreshedCalendar = {
                                delay(500L)
                                Result.success(ContributionCalendar())
                            },
                            saveCachedCalendar = { _, _ -> },
                            updateWidgets = { widgetsUpdated = true },
                        )
                    } catch (ce: CancellationException) {
                        caughtCancellation = ce
                        throw ce
                    }
                }
            runCurrent()
            job.cancel(CancellationException("refresh cancelled"))
            advanceUntilIdle()

            assertFalse("updateWidgets must not run after cancellation", widgetsUpdated)
            assertNotNull("Expected CancellationException to propagate", caughtCancellation)
        }

    @Test
    fun formatRelativeTime_parsesIso8601ForEnglishAndChinese_andKeepsLegacyFallback() {
        val fiveMinutesAgoIso = Instant.now().minus(5, ChronoUnit.MINUTES).toString()

        val enFormatted = LitHubWidgetLogic.formatRelativeTime(fiveMinutesAgoIso, isChinese = false)
        val zhFormatted = LitHubWidgetLogic.formatRelativeTime(fiveMinutesAgoIso, isChinese = true)

        assertTrue("Expected English relative time, got '$enFormatted'", enFormatted.endsWith("m ago"))
        assertTrue("Expected Chinese relative time, got '$zhFormatted'", zhFormatted.endsWith("分钟前"))

        assertEquals("刚刚", LitHubWidgetLogic.formatRelativeTime("Just now", isChinese = true))
        assertEquals("12分钟前", LitHubWidgetLogic.formatRelativeTime("12m ago", isChinese = true))
        assertEquals("3小时前", LitHubWidgetLogic.formatRelativeTime("3h ago", isChinese = true))
        assertEquals("12m ago", LitHubWidgetLogic.formatRelativeTime("12m ago", isChinese = false))
    }

    @Test
    fun summaryNotificationTargetUrl_routesAllNotificationTypesViaSharedCoreRouter() {
        fun sampleNotification(
            subjectType: String,
            repoFullName: String = "xihale/lithub",
            subjectNumber: Int? = null,
            subjectUrl: String? = null,
            latestCommentUrl: String? = null,
        ) = NotificationItem(
            id = "n-1",
            repoFullName = repoFullName,
            title = "Update",
            subjectType = subjectType,
            subjectNumber = subjectNumber,
            reason = NotificationReason.MENTION,
            authorLogin = "xihale",
            updatedAtRelative = "5m",
            subjectUrl = subjectUrl,
            latestCommentUrl = latestCommentUrl,
        )

        assertEquals(
            "https://github.com/xihale/lithub/commit/abcdef1234",
            summaryNotificationTargetUrl(
                sampleNotification(
                    subjectType = "Commit",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/commits/abcdef1234",
                ),
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/discussions/19",
            summaryNotificationTargetUrl(
                sampleNotification(
                    subjectType = "Discussion",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/discussions/19",
                ),
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/releases?release_id=321",
            summaryNotificationTargetUrl(
                sampleNotification(
                    subjectType = "Release",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/releases/321",
                ),
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/actions/runs/998877",
            summaryNotificationTargetUrl(
                sampleNotification(
                    subjectType = "WorkflowRun",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/actions/runs/998877",
                ),
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/security/dependabot",
            summaryNotificationTargetUrl(sampleNotification(subjectType = "RepositoryVulnerabilityAlert")),
        )
        assertEquals(
            "https://github.com/xihale/lithub/invitations",
            summaryNotificationTargetUrl(sampleNotification(subjectType = "RepositoryInvitation")),
        )
        assertEquals(
            "https://github.com/xihale/lithub/pull/42#discussion_r77",
            summaryNotificationTargetUrl(
                sampleNotification(
                    subjectType = "PullRequest",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/pulls/42",
                    latestCommentUrl = "https://api.github.com/repos/xihale/lithub/pulls/comments/77",
                ),
            ),
        )
        assertNull(
            summaryNotificationTargetUrl(
                sampleNotification(subjectType = "Issue", repoFullName = "invalid", subjectNumber = 1),
            ),
        )
    }

    @Test
    fun loadWidgetSnapshot_returnsLoadedSnapshotWhenSignedIn() =
        runBlocking {
            var preloaded = false
            val result =
                loadWidgetSnapshot(
                    awaitPreload = { preloaded = true },
                    readWebBaseUrl = { "https://ghe.example.com" },
                    readThemeMode = { ThemeMode.DARK },
                    readUserLogin = { "octocat" },
                    onSignedOut = { _, _ -> fail("should not invoke onSignedOut") },
                    onError = { _, _ -> fail("should not invoke onError") },
                    load = { userLogin, themeMode, webBaseUrl ->
                        "$userLogin|$themeMode|$webBaseUrl"
                    },
                )

            assertTrue(preloaded)
            assertEquals("octocat|DARK|https://ghe.example.com", result)
        }

    @Test
    fun loadWidgetSnapshot_returnsSignedOutOnNullOrBlankLogin() =
        runBlocking {
            var loadCalls = 0
            val blankResult =
                loadWidgetSnapshot(
                    awaitPreload = {},
                    readWebBaseUrl = { "https://ghe.example.com" },
                    readThemeMode = { ThemeMode.LIGHT },
                    readUserLogin = { "   " },
                    onSignedOut = { themeMode, webBaseUrl -> "signed-out|$themeMode|$webBaseUrl" },
                    onError = { _, _ -> fail("should not invoke onError") },
                    load = { _, _, _ ->
                        loadCalls += 1
                        "loaded"
                    },
                )
            val nullResult =
                loadWidgetSnapshot(
                    awaitPreload = {},
                    readWebBaseUrl = { "https://github.com" },
                    readThemeMode = { ThemeMode.DARK },
                    readUserLogin = { null },
                    onSignedOut = { themeMode, webBaseUrl -> "signed-out|$themeMode|$webBaseUrl" },
                    onError = { _, _ -> fail("should not invoke onError") },
                    load = { _, _, _ ->
                        loadCalls += 1
                        "loaded"
                    },
                )

            assertEquals("signed-out|LIGHT|https://ghe.example.com", blankResult)
            assertEquals("signed-out|DARK|https://github.com", nullResult)
            assertEquals(0, loadCalls)
        }

    @Test
    fun loadWidgetSnapshot_returnsErrorWithResolvedStateOnThrowable() =
        runBlocking {
            val preloadError =
                loadWidgetSnapshot(
                    awaitPreload = { error("preload failed") },
                    readWebBaseUrl = { "https://github.com" },
                    readThemeMode = { ThemeMode.DARK },
                    readUserLogin = { "octocat" },
                    onSignedOut = { _, _ -> fail("should not invoke onSignedOut") },
                    onError = { isSignedIn, themeMode -> "error|$isSignedIn|$themeMode" },
                    load = { _, _, _ -> fail("should not invoke load") },
                )
            assertEquals("error|false|SYSTEM", preloadError)

            val loginReadError =
                loadWidgetSnapshot(
                    awaitPreload = {},
                    readWebBaseUrl = { "https://github.com" },
                    readThemeMode = { ThemeMode.LIGHT },
                    readUserLogin = { error("user flow failed") },
                    onSignedOut = { _, _ -> fail("should not invoke onSignedOut") },
                    onError = { isSignedIn, themeMode -> "error|$isSignedIn|$themeMode" },
                    load = { _, _, _ -> fail("should not invoke load") },
                )
            assertEquals("error|false|LIGHT", loginReadError)

            val loadError =
                loadWidgetSnapshot(
                    awaitPreload = {},
                    readWebBaseUrl = { "https://github.com" },
                    readThemeMode = { ThemeMode.DARK },
                    readUserLogin = { "octocat" },
                    onSignedOut = { _, _ -> fail("should not invoke onSignedOut") },
                    onError = { isSignedIn, themeMode -> "error|$isSignedIn|$themeMode" },
                    load = { _, _, _ -> error("load failed") },
                )
            assertEquals("error|true|DARK", loadError)
        }

    @Test
    fun loadWidgetSnapshot_propagatesCancellationException() =
        runBlocking {
            try {
                loadWidgetSnapshot(
                    awaitPreload = { throw CancellationException("preload cancelled") },
                    readWebBaseUrl = { "https://github.com" },
                    readThemeMode = { ThemeMode.SYSTEM },
                    readUserLogin = { "octocat" },
                    onSignedOut = { _, _ -> "signed-out" },
                    onError = { _, _ -> "error" },
                    load = { _, _, _ -> "loaded" },
                )
                fail("Expected CancellationException from preload to propagate")
            } catch (expected: CancellationException) {
                assertEquals("preload cancelled", expected.message)
            }

            try {
                loadWidgetSnapshot(
                    awaitPreload = {},
                    readWebBaseUrl = { "https://github.com" },
                    readThemeMode = { ThemeMode.DARK },
                    readUserLogin = { "octocat" },
                    onSignedOut = { _, _ -> "signed-out" },
                    onError = { _, _ -> "error" },
                    load = { _, _, _ -> throw CancellationException("load cancelled") },
                )
                fail("Expected CancellationException from load to propagate")
            } catch (expected: CancellationException) {
                assertEquals("load cancelled", expected.message)
            }
        }

    private fun fakeRepo(
        owner: String,
        name: String,
        stars: Int,
        isPinned: Boolean = false,
    ): RepoSummary =
        RepoSummary(
            id = "$owner/$name",
            owner = owner,
            name = name,
            description = "",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFF7F52FF,
            starsCount = stars,
            forksCount = 0,
            openIssuesCount = 0,
            openPrsCount = 0,
            isPinned = isPinned,
        )
}
