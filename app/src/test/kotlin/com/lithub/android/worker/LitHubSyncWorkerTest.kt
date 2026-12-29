package com.lithub.android.worker

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TokenRefreshResult
import com.lithub.android.core.model.TokenRefresher
import com.lithub.android.core.model.WorkingHoursConfig
import com.lithub.android.navigation.GitHubDeepLinkParser
import com.lithub.android.navigation.IssueDetailRoute
import com.lithub.android.navigation.LitHubRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

class LitHubSyncWorkerTest {
    private fun notification(
        subjectType: String,
        repoFullName: String = "xihale/lithub",
        subjectNumber: Int? = null,
        subjectUrl: String? = null,
        latestCommentUrl: String? = null,
    ) = NotificationItem(
        id = "n-1",
        repoFullName = repoFullName,
        title = "Sample notification",
        subjectType = subjectType,
        subjectNumber = subjectNumber,
        reason = NotificationReason.MENTION,
        authorLogin = "xihale",
        updatedAtRelative = "2m",
        subjectUrl = subjectUrl,
        latestCommentUrl = latestCommentUrl,
    )

    private class FakeUserPreferencesStore(
        private var accessToken: String? = "gho_test_token",
        private var backgroundSyncEnabledValue: Boolean = true,
        private var backgroundSyncIntervalValue: Int = 30,
        private var lastNotifiedMsValue: Long = 0L,
        private var workingHoursValue: WorkingHoursConfig = WorkingHoursConfig.Default,
        private var alertReasonsValue: Set<NotificationReason> = WorkingHoursConfig.DEFAULT_ALERT_REASONS,
    ) : UserPreferencesStore {
        var lastSecurityNotifiedMsValue: Long = 0L
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
        override val cachedUserFlow: Flow<GitHubUser?> = MutableStateFlow(null)

        override suspend fun setThemeMode(mode: ThemeMode) = Unit

        override suspend fun setCodeTheme(theme: CodeTheme) = Unit

        override suspend fun getAccessToken(): String? = accessToken

        override suspend fun setAccessToken(token: String?) {
            accessToken = token
        }

        override suspend fun setOAuthClientId(clientId: String?) = Unit

        override suspend fun setCachedUser(user: GitHubUser?) = Unit

        override suspend fun getPendingPkceSession(): PendingPkceSession? = null

        override suspend fun setPendingPkceSession(session: PendingPkceSession?) = Unit

        override suspend fun clearAuthSession() = Unit

        override suspend fun getBackgroundSyncEnabled(): Boolean = backgroundSyncEnabledValue

        override suspend fun setBackgroundSyncEnabled(enabled: Boolean) {
            backgroundSyncEnabledValue = enabled
        }

        override suspend fun getBackgroundSyncIntervalMinutes(): Int = backgroundSyncIntervalValue

        override suspend fun setBackgroundSyncIntervalMinutes(minutes: Int) {
            backgroundSyncIntervalValue = minutes
        }

        override suspend fun getLastNotifiedTimestampMs(): Long = lastNotifiedMsValue

        override suspend fun setLastNotifiedTimestampMs(timestampMs: Long) {
            lastNotifiedMsValue = timestampMs
        }

        override suspend fun getLastSecurityNotifiedTimestampMs(): Long = lastSecurityNotifiedMsValue

        override suspend fun setLastSecurityNotifiedTimestampMs(timestampMs: Long) {
            lastSecurityNotifiedMsValue = timestampMs
        }

        override suspend fun getWorkingHoursConfig(): WorkingHoursConfig = workingHoursValue

        override suspend fun setWorkingHoursConfig(config: WorkingHoursConfig) {
            workingHoursValue = config
        }

        override suspend fun getAlertReasons(): Set<NotificationReason> = alertReasonsValue

        override suspend fun setAlertReasons(reasons: Set<NotificationReason>) {
            alertReasonsValue = reasons
        }
    }

    private class FakeSyncRepository(
        var notifications: List<NotificationItem> = emptyList(),
    ) : LitHubRepository by unimplementedRepo {
        var replayCalls = 0
        var backgroundSyncCalls = 0

        override suspend fun replayPendingActions(): Result<Int> {
            replayCalls++
            return Result.success(0)
        }

        override suspend fun syncNotificationsForBackground(): Result<List<NotificationItem>> {
            backgroundSyncCalls++
            return Result.success(notifications)
        }

        private companion object {
            val unimplementedRepo: LitHubRepository =
                Proxy.newProxyInstance(
                    LitHubRepository::class.java.classLoader,
                    arrayOf(LitHubRepository::class.java),
                ) { _, method, _ ->
                    throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
                } as LitHubRepository
        }
    }

    private class FakeTokenRefresher : TokenRefresher {
        override suspend fun refreshOnUnauthorized(failedToken: String?): TokenRefreshResult =
            TokenRefreshResult.NoRefreshToken

        override suspend fun refreshIfExpiringSoon(): TokenRefreshResult = TokenRefreshResult.NoRefreshToken
    }

    private fun notification(
        id: String,
        reason: NotificationReason,
        updatedAtEpochMs: Long,
        isUnread: Boolean = true,
        isDone: Boolean = false,
    ): NotificationItem =
        NotificationItem(
            id = id,
            repoFullName = "octocat/lithub",
            title = "Notification $id",
            subjectType = "PullRequest",
            subjectNumber = 42,
            reason = reason,
            updatedAtRelative = "5m ago",
            authorLogin = "octocat",
            isUnread = isUnread,
            isDone = isDone,
            updatedAtEpochMs = updatedAtEpochMs,
        )

    private fun utcMs(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Long = LocalDateTime.of(year, month, day, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun `reasonLabelRes provides valid string resource for every NotificationReason`() {
        NotificationReason.entries.forEach { reason ->
            assertTrue(
                "Expected non-zero string resource for $reason",
                LitHubSyncWorker.reasonLabelRes(reason) != 0,
            )
        }
    }

    @Test
    fun `estimateNotificationTimestampMs parses ISO-8601 UTC and offset timestamps first`() {
        val nowMs = 1_800_000_000_000L
        val utcIso = "2026-04-10T12:30:00Z"
        val offsetIso = "2026-04-10T20:30:00+08:00"
        val expectedMs = Instant.parse(utcIso).toEpochMilli()

        assertEquals(expectedMs, LitHubSyncWorker.estimateNotificationTimestampMs(utcIso, nowMs))
        assertEquals(expectedMs, LitHubSyncWorker.estimateNotificationTimestampMs(offsetIso, nowMs))
    }

    @Test
    fun `estimateNotificationTimestampMs falls back to legacy English relative timestamps`() {
        val nowMs = 1_800_000_000_000L

        assertEquals(nowMs, LitHubSyncWorker.estimateNotificationTimestampMs("Just now", nowMs))
        assertEquals(
            nowMs - TimeUnit.MINUTES.toMillis(5),
            LitHubSyncWorker.estimateNotificationTimestampMs("5m ago", nowMs),
        )
        assertEquals(
            nowMs - TimeUnit.HOURS.toMillis(2),
            LitHubSyncWorker.estimateNotificationTimestampMs("2h ago", nowMs),
        )
        assertEquals(
            nowMs - TimeUnit.DAYS.toMillis(3),
            LitHubSyncWorker.estimateNotificationTimestampMs("3d ago", nowMs),
        )
        assertEquals(nowMs, LitHubSyncWorker.estimateNotificationTimestampMs("", nowMs))
    }

    @Test
    fun `deepLinkUriFor routes pr, issue, and release notifications with anchors and ids`() {
        val prReviewUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "PullRequest",
                    subjectNumber = null,
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/pulls/12",
                    latestCommentUrl = "https://api.github.com/repos/xihale/lithub/pulls/comments/555111",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/pull/12#discussion_r555111", prReviewUri)
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "xihale/lithub",
                number = 12,
                targetReviewCommentId = 555111L,
            ),
            GitHubDeepLinkParser.parse(prReviewUri),
        )

        val issueCommentUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "issue",
                    subjectNumber = 88,
                    latestCommentUrl = "https://api.github.com/repos/xihale/lithub/issues/comments/999",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/issues/88#issuecomment-999", issueCommentUri)
        assertEquals(
            IssueDetailRoute(owner = "xihale", repo = "lithub", number = 88, targetCommentId = 999L),
            GitHubDeepLinkParser.parse(issueCommentUri),
        )

        val releaseUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "Release",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/releases/9876543210",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/releases?release_id=9876543210", releaseUri)
        assertEquals(
            LitHubRoute.RepoReleases(owner = "xihale", repo = "lithub", releaseId = 9876543210L),
            GitHubDeepLinkParser.parse(releaseUri),
        )
    }

    @Test
    fun `deepLinkUriFor routes commit, workflow run, and check suite notifications`() {
        val commitUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "Commit",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/commits/afdb7fd1234567890",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/commit/afdb7fd1234567890", commitUri)
        assertEquals(
            LitHubRoute.CommitDetail(owner = "xihale", repo = "lithub", sha = "afdb7fd1234567890"),
            GitHubDeepLinkParser.parse(commitUri),
        )

        val workflowRunUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "WorkflowRun",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/actions/runs/445566",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/actions/runs/445566", workflowRunUri)
        assertEquals(
            LitHubRoute.WorkflowRunDetail(owner = "xihale", repo = "lithub", runId = 445566L),
            GitHubDeepLinkParser.parse(workflowRunUri),
        )

        val checkSuiteUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "CheckSuite"),
            )
        assertEquals("https://github.com/xihale/lithub/actions", checkSuiteUri)
        assertEquals(
            LitHubRoute.RepoActions(owner = "xihale", repo = "lithub"),
            GitHubDeepLinkParser.parse(checkSuiteUri),
        )
    }

    @Test
    fun `deepLinkUriFor routes web-only targets and fallbacks cleanly`() {
        val discussionUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "Discussion",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/discussions/7",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/discussions/7", discussionUri)
        assertEquals(
            LitHubRoute.RepoDiscussions(owner = "xihale", repo = "lithub", discussionNumber = 7),
            GitHubDeepLinkParser.parse(discussionUri),
        )

        val securityUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "RepositoryVulnerabilityAlert"),
            )
        assertEquals("https://github.com/xihale/lithub/security/dependabot", securityUri)
        assertEquals(
            LitHubRoute.RepoSecurity(owner = "xihale", repo = "lithub"),
            GitHubDeepLinkParser.parse(securityUri),
        )

        val dependabotUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "RepositoryDependabotAlertsThread"),
            )
        assertEquals("https://github.com/xihale/lithub/security/dependabot", dependabotUri)
        assertEquals(
            LitHubRoute.RepoSecurity(owner = "xihale", repo = "lithub"),
            GitHubDeepLinkParser.parse(dependabotUri),
        )

        val invitationUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "RepositoryInvitation"),
            )
        assertEquals("https://github.com/xihale/lithub/invitations", invitationUri)
        assertNull(GitHubDeepLinkParser.parse(invitationUri))

        val unknownTypeUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "FutureGitHubType"),
            )
        assertEquals("https://github.com/xihale/lithub", unknownTypeUri)
        assertEquals(LitHubRoute.Repo(owner = "xihale", name = "lithub"), GitHubDeepLinkParser.parse(unknownTypeUri))

        val invalidRepoUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "Issue", repoFullName = "invalid", subjectNumber = 1),
            )
        assertEquals("lithub://tab/inbox", invalidRepoUri)
    }

    @Test
    fun `off-hours sync suppresses alerts, holds watermark, updates widgets, and sends catch-up digest`() =
        runBlocking {
            // Friday 17:30 UTC was the last active sync watermark
            val fridayWatermark = utcMs(2026, 6, 5, 17, 30)
            val prefs =
                FakeUserPreferencesStore(
                    lastNotifiedMsValue = fridayWatermark,
                    workingHoursValue =
                        WorkingHoursConfig(
                            enabled = true,
                            activeDays = WorkingHoursConfig.DEFAULT_ACTIVE_DAYS,
                            startMinuteOfDay = 9 * 60,
                            endMinuteOfDay = 18 * 60,
                            deferredDigestEnabled = true,
                            securityAlertsBypassWorkingHours = false,
                        ),
                )

            // Sunday 14:00 UTC: two new alerts arrive off-hours
            val sundaySyncTime = utcMs(2026, 6, 7, 14, 0)
            val mentionUnread =
                notification(
                    id = "1",
                    reason = NotificationReason.MENTION,
                    updatedAtEpochMs = utcMs(2026, 6, 7, 13, 0),
                )
            val reviewReadBeforeMonday =
                notification(
                    id = "2",
                    reason = NotificationReason.REVIEW_REQUESTED,
                    updatedAtEpochMs = utcMs(2026, 6, 7, 13, 30),
                )

            val repo = FakeSyncRepository(notifications = listOf(mentionUnread, reviewReadBeforeMonday))
            val postedBatches = mutableListOf<List<NotificationItem>>()
            var widgetUpdates = 0

            LitHubSyncWorker.executeSync(
                repository = repo,
                preferences = prefs,
                tokenRefresher = FakeTokenRefresher(),
                nowMs = sundaySyncTime,
                zoneId = ZoneOffset.UTC,
                onPostNotifications = { postedBatches.add(it) },
                onUpdateWidgets = { widgetUpdates++ },
            )

            // Off-hours: sync, replay, and widgets still run, but zero alerts post and watermark is held
            assertEquals(1, repo.replayCalls)
            assertEquals(1, repo.backgroundSyncCalls)
            assertEquals(1, widgetUpdates)
            assertTrue(postedBatches.isEmpty())
            assertEquals(fridayWatermark, prefs.getLastNotifiedTimestampMs())

            // User reads thread #2 on Sunday evening before Monday working hours resume
            repo.notifications =
                listOf(
                    mentionUnread,
                    reviewReadBeforeMonday.copy(isUnread = false),
                    notification(
                        id = "3",
                        reason = NotificationReason.ASSIGN,
                        updatedAtEpochMs = utcMs(2026, 6, 8, 8, 30),
                    ),
                )

            // Monday 09:05 UTC: working hours resume -> grouped digest posts only still-unread matching items
            val mondayMorning = utcMs(2026, 6, 8, 9, 5)
            LitHubSyncWorker.executeSync(
                repository = repo,
                preferences = prefs,
                tokenRefresher = FakeTokenRefresher(),
                nowMs = mondayMorning,
                zoneId = ZoneOffset.UTC,
                onPostNotifications = { postedBatches.add(it) },
                onUpdateWidgets = { widgetUpdates++ },
            )

            assertEquals(1, postedBatches.size)
            assertEquals(listOf("1", "3"), postedBatches.single().map { it.id })
            assertEquals(mondayMorning, prefs.getLastNotifiedTimestampMs())
            assertEquals(2, widgetUpdates)
        }

    @Test
    fun `off-hours sync advances watermark when deferred digest is disabled`() =
        runBlocking {
            val fridayWatermark = utcMs(2026, 6, 5, 17, 30)
            val prefs =
                FakeUserPreferencesStore(
                    lastNotifiedMsValue = fridayWatermark,
                    workingHoursValue =
                        WorkingHoursConfig(
                            enabled = true,
                            activeDays = WorkingHoursConfig.DEFAULT_ACTIVE_DAYS,
                            startMinuteOfDay = 9 * 60,
                            endMinuteOfDay = 18 * 60,
                            deferredDigestEnabled = false,
                        ),
                )

            val sundaySyncTime = utcMs(2026, 6, 7, 14, 0)
            val repo =
                FakeSyncRepository(
                    notifications =
                        listOf(
                            notification("1", NotificationReason.MENTION, utcMs(2026, 6, 7, 13, 0)),
                        ),
                )
            val postedBatches = mutableListOf<List<NotificationItem>>()

            LitHubSyncWorker.executeSync(
                repository = repo,
                preferences = prefs,
                tokenRefresher = FakeTokenRefresher(),
                nowMs = sundaySyncTime,
                zoneId = ZoneOffset.UTC,
                onPostNotifications = { postedBatches.add(it) },
                onUpdateWidgets = {},
            )

            assertTrue(postedBatches.isEmpty())
            assertEquals(sundaySyncTime, prefs.getLastNotifiedTimestampMs())

            // Monday morning: Sunday's item is older than Sunday's watermark so no digest is posted
            LitHubSyncWorker.executeSync(
                repository = repo,
                preferences = prefs,
                tokenRefresher = FakeTokenRefresher(),
                nowMs = utcMs(2026, 6, 8, 9, 5),
                zoneId = ZoneOffset.UTC,
                onPostNotifications = { postedBatches.add(it) },
                onUpdateWidgets = {},
            )
            assertTrue(postedBatches.isEmpty())
        }

    @Test
    fun `security alert bypass posts only security alerts off-hours when enabled`() =
        runBlocking {
            val prefs =
                FakeUserPreferencesStore(
                    lastNotifiedMsValue = utcMs(2026, 6, 7, 10, 0),
                    workingHoursValue =
                        WorkingHoursConfig(
                            enabled = true,
                            activeDays = setOf(DayOfWeek.MONDAY),
                            startMinuteOfDay = 9 * 60,
                            endMinuteOfDay = 18 * 60,
                            deferredDigestEnabled = true,
                            securityAlertsBypassWorkingHours = true,
                        ),
                )

            val repo =
                FakeSyncRepository(
                    notifications =
                        listOf(
                            notification("mention-1", NotificationReason.MENTION, utcMs(2026, 6, 7, 12, 0)),
                            notification("sec-1", NotificationReason.SECURITY_ALERT, utcMs(2026, 6, 7, 12, 5)),
                        ),
                )
            val postedBatches = mutableListOf<List<NotificationItem>>()

            LitHubSyncWorker.executeSync(
                repository = repo,
                preferences = prefs,
                tokenRefresher = FakeTokenRefresher(),
                nowMs = utcMs(2026, 6, 7, 13, 0),
                zoneId = ZoneOffset.UTC,
                onPostNotifications = { postedBatches.add(it) },
                onUpdateWidgets = {},
            )

            assertEquals(1, postedBatches.size)
            assertEquals(listOf("sec-1"), postedBatches.single().map { it.id })
        }

    @Test
    fun `worker filters notifications using persisted alert reasons instead of hardcoded defaults`() =
        runBlocking {
            val prefs =
                FakeUserPreferencesStore(
                    lastNotifiedMsValue = utcMs(2026, 6, 8, 9, 0),
                    alertReasonsValue = setOf(NotificationReason.REVIEW_REQUESTED, NotificationReason.COMMENT),
                )

            val repo =
                FakeSyncRepository(
                    notifications =
                        listOf(
                            notification("review", NotificationReason.REVIEW_REQUESTED, utcMs(2026, 6, 8, 10, 0)),
                            notification("comment", NotificationReason.COMMENT, utcMs(2026, 6, 8, 10, 5)),
                            notification("team", NotificationReason.TEAM_MENTION, utcMs(2026, 6, 8, 10, 10)),
                            notification("assign", NotificationReason.ASSIGN, utcMs(2026, 6, 8, 10, 15)),
                        ),
                )
            val postedBatches = mutableListOf<List<NotificationItem>>()

            LitHubSyncWorker.executeSync(
                repository = repo,
                preferences = prefs,
                tokenRefresher = FakeTokenRefresher(),
                nowMs = utcMs(2026, 6, 8, 10, 30),
                zoneId = ZoneOffset.UTC,
                onPostNotifications = { postedBatches.add(it) },
                onUpdateWidgets = {},
            )

            assertEquals(1, postedBatches.size)
            assertEquals(listOf("review", "comment"), postedBatches.single().map { it.id })
        }

    @Test
    fun `off-hours security alert posts once, allows later update, and is omitted from morning digest`() =
        runBlocking {
            val initialWatermark = utcMs(2026, 6, 7, 10, 0)
            val prefs =
                FakeUserPreferencesStore(
                    lastNotifiedMsValue = initialWatermark,
                    workingHoursValue =
                        WorkingHoursConfig(
                            enabled = true,
                            activeDays = setOf(DayOfWeek.MONDAY),
                            startMinuteOfDay = 9 * 60,
                            endMinuteOfDay = 18 * 60,
                            deferredDigestEnabled = true,
                            securityAlertsBypassWorkingHours = true,
                        ),
                )
            val mention = notification("mention-1", NotificationReason.MENTION, utcMs(2026, 6, 7, 12, 0))
            val sec1 = notification("sec-1", NotificationReason.SECURITY_ALERT, utcMs(2026, 6, 7, 12, 5))
            val repo = FakeSyncRepository(notifications = listOf(mention, sec1))
            val postedBatches = mutableListOf<List<NotificationItem>>()

            suspend fun runSync(nowMs: Long) =
                LitHubSyncWorker.executeSync(
                    repository = repo,
                    preferences = prefs,
                    tokenRefresher = FakeTokenRefresher(),
                    nowMs = nowMs,
                    zoneId = ZoneOffset.UTC,
                    onPostNotifications = { postedBatches.add(it) },
                    onUpdateWidgets = {},
                )

            // Cycle 1 (off-hours): security alert posts once, security watermark advances, general watermark held
            val firstOffHours = utcMs(2026, 6, 7, 13, 0)
            runSync(firstOffHours)
            assertEquals(listOf(listOf("sec-1")), postedBatches.map { b -> b.map { it.id } })
            assertEquals(initialWatermark, prefs.getLastNotifiedTimestampMs())
            assertEquals(firstOffHours, prefs.getLastSecurityNotifiedTimestampMs())

            // Cycle 2 (off-hours): same unread security alert does not repeat
            runSync(utcMs(2026, 6, 7, 13, 30))
            assertEquals(1, postedBatches.size)
            assertEquals(initialWatermark, prefs.getLastNotifiedTimestampMs())
            assertEquals(firstOffHours, prefs.getLastSecurityNotifiedTimestampMs())

            // Cycle 3 (off-hours): updated security alert timestamp posts once and advances security watermark
            val updatedSec1 = sec1.copy(updatedAtEpochMs = utcMs(2026, 6, 7, 13, 45))
            val thirdOffHours = utcMs(2026, 6, 7, 14, 0)
            repo.notifications = listOf(mention, updatedSec1)
            runSync(thirdOffHours)
            assertEquals(listOf(listOf("sec-1"), listOf("sec-1")), postedBatches.map { b -> b.map { it.id } })
            assertEquals(initialWatermark, prefs.getLastNotifiedTimestampMs())
            assertEquals(thirdOffHours, prefs.getLastSecurityNotifiedTimestampMs())

            // Cycle 4 (Monday working hours): deferred non-security alerts post, already-notified sec-1 is omitted
            val assign = notification("assign-1", NotificationReason.ASSIGN, utcMs(2026, 6, 8, 8, 30))
            val mondayMorning = utcMs(2026, 6, 8, 9, 5)
            repo.notifications = listOf(mention, updatedSec1, assign)
            runSync(mondayMorning)
            assertEquals(listOf("mention-1", "assign-1"), postedBatches.last().map { it.id })
            assertEquals(mondayMorning, prefs.getLastNotifiedTimestampMs())
            assertEquals(mondayMorning, prefs.getLastSecurityNotifiedTimestampMs())
        }

    @Test
    fun `off-hours sync advances both watermarks when deferred digest is disabled`() =
        runBlocking {
            val fridayWatermark = utcMs(2026, 6, 5, 17, 30)
            val prefs =
                FakeUserPreferencesStore(
                    lastNotifiedMsValue = fridayWatermark,
                    workingHoursValue =
                        WorkingHoursConfig(
                            enabled = true,
                            activeDays = WorkingHoursConfig.DEFAULT_ACTIVE_DAYS,
                            startMinuteOfDay = 9 * 60,
                            endMinuteOfDay = 18 * 60,
                            deferredDigestEnabled = false,
                            securityAlertsBypassWorkingHours = true,
                        ),
                ).apply {
                    lastSecurityNotifiedMsValue = fridayWatermark
                }
            val repo =
                FakeSyncRepository(
                    notifications =
                        listOf(
                            notification("mention-1", NotificationReason.MENTION, utcMs(2026, 6, 7, 13, 0)),
                        ),
                )
            val sundaySync = utcMs(2026, 6, 7, 14, 0)

            LitHubSyncWorker.executeSync(
                repository = repo,
                preferences = prefs,
                tokenRefresher = FakeTokenRefresher(),
                nowMs = sundaySync,
                zoneId = ZoneOffset.UTC,
                onPostNotifications = {},
                onUpdateWidgets = {},
            )

            assertEquals(sundaySync, prefs.getLastNotifiedTimestampMs())
            assertEquals(sundaySync, prefs.getLastSecurityNotifiedTimestampMs())
        }
}
