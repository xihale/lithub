package com.lithub.android.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.system.measureNanoTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class LitHubDatabaseProjectionBenchmarkTest {
    private lateinit var database: LitHubDatabase
    private lateinit var repoDao: RepoDao
    private lateinit var homeCacheDao: HomeCacheDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, LitHubDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repoDao = database.repoDao()
        homeCacheDao = database.homeCacheDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `projection queries omit large blobs, preserve detail fallbacks, and outperform SELECT star`() = runBlocking {
        val repoReadme = "# Repository README\n" + "R".repeat(30 * 1024)
        val prBody = "## Pull Request Description\n" + "B".repeat(15 * 1024)

        val repos =
            List(50) { index ->
                RepoEntity(
                    id = "repo-$index",
                    owner = "xihale",
                    name = "lithub-$index",
                    description = "Repository description $index",
                    primaryLanguage = "Kotlin",
                    languageColorHex = 0xFFA97BFFL,
                    starsCount = 1_000 - index,
                    forksCount = 100 + index,
                    openIssuesCount = 10 + index,
                    openPrsCount = 2,
                    defaultBranch = "main",
                    isStarred = index % 2 == 0,
                    isPinned = index < 5,
                    isPrivate = false,
                    updatedAtRelative = "2h ago",
                    readmePreview = repoReadme,
                )
            }
        val prs =
            List(20) { index ->
                ActivePrEntity(
                    id = "pr-$index",
                    repoFullName = "xihale/lithub-$index",
                    number = 100 + index,
                    title = "Optimize projection #$index",
                    body = prBody,
                    authorLogin = "octocat",
                    authorAvatarUrl = "https://example.com/avatar.png",
                    state = "OPEN",
                    sourceBranch = "feat/proj-$index",
                    targetBranch = "main",
                    createdAtRelative = "1h ago",
                    additions = 120,
                    deletions = 40,
                    changedFilesCount = 6,
                    checksPassed = 4,
                    checksTotal = 4,
                    checksStatus = "SUCCESS",
                    labelsJoined = "perf\u001Fdatabase",
                    isDraft = false,
                    orderIndex = index,
                )
            }

        repoDao.replaceAll(repos)
        homeCacheDao.replaceActivePrs(prs)

        // Verify RepoSummaryProjection omits readmePreview while preserving all metadata and ordering.
        val repoSummaries = repoDao.observeAllSummaries().first()
        assertEquals(50, repoSummaries.size)
        assertEquals("repo-0", repoSummaries.first().id)
        assertEquals("lithub-0", repoSummaries.first().name)
        assertTrue(repoSummaries.first().isPinned)
        assertEquals(1_000, repoSummaries.first().starsCount)
        assertFalse(
            "RepoSummaryProjection must not declare readmePreview",
            RepoSummaryProjection::class.java.declaredFields.any { it.name == "readmePreview" },
        )

        // Verify single-item repo query still loads full 30 KB readmePreview.
        val fullRepo = repoDao.observeByFullName("XIHALE", "LITHUB-0").first()
        assertNotNull(fullRepo)
        assertEquals(repoReadme.length, fullRepo!!.readmePreview.length)

        // Verify ActivePrSummaryProjection omits body while preserving orderIndex ASC ordering.
        val prSummaries = homeCacheDao.observeActivePrSummaries().first()
        assertEquals(20, prSummaries.size)
        assertEquals((0 until 20).toList(), prSummaries.map { it.orderIndex })
        assertFalse(
            "ActivePrSummaryProjection must not declare body",
            ActivePrSummaryProjection::class.java.declaredFields.any { it.name == "body" },
        )

        // Verify single-item PR query loads full 15 KB body with case-insensitive repoFullName lookup.
        val fullPr = homeCacheDao.observeActivePrByKey("XIHALE/LITHUB-7", 107).first()
        assertNotNull(fullPr)
        assertEquals(prBody.length, fullPr!!.body.length)
        assertEquals("pr-7", fullPr.id)

        // Measure raw SQLite cursor byte volume for projection vs SELECT *.
        val db = database.openHelper.readableDatabase
        val fullRepoBytes =
            measureCursorPayloadBytes(
                db,
                "SELECT * FROM repos ORDER BY isPinned DESC, starsCount DESC",
            )
        val projectedRepoBytes =
            measureCursorPayloadBytes(
                db,
                """
                    SELECT id, owner, name, description, primaryLanguage, languageColorHex,
                           starsCount, forksCount, openIssuesCount, openPrsCount, defaultBranch,
                           isStarred, isPinned, isPrivate, updatedAtRelative
                    FROM repos ORDER BY isPinned DESC, starsCount DESC
                """.trimIndent(),
            )
        val fullPrBytes =
            measureCursorPayloadBytes(
                db,
                "SELECT * FROM active_pull_requests ORDER BY orderIndex ASC",
            )
        val projectedPrBytes =
            measureCursorPayloadBytes(
                db,
                """
                    SELECT id, repoFullName, number, title, authorLogin, authorAvatarUrl,
                           state, sourceBranch, targetBranch, createdAtRelative, additions,
                           deletions, changedFilesCount, checksPassed, checksTotal,
                           checksStatus, labelsJoined, isDraft, orderIndex
                    FROM active_pull_requests ORDER BY orderIndex ASC
                """.trimIndent(),
            )

        assertTrue(
            "Expected projected repos cursor bytes ($projectedRepoBytes) << full SELECT * ($fullRepoBytes)",
            projectedRepoBytes * 10 < fullRepoBytes,
        )
        assertTrue(
            "Expected projected PRs cursor bytes ($projectedPrBytes) << full SELECT * ($fullPrBytes)",
            projectedPrBytes * 10 < fullPrBytes,
        )

        // Warmup before timing Room Flow deserialization.
        repeat(5) {
            repoDao.observeAll().first()
            repoDao.observeAllSummaries().first()
            homeCacheDao.observeActivePrs().first()
            homeCacheDao.observeActivePrSummaries().first()
        }

        val iterations = 25
        val fullRepoNs =
            measureNanoTime {
                repeat(iterations) { repoDao.observeAll().first() }
            }
        val projectedRepoNs =
            measureNanoTime {
                repeat(iterations) { repoDao.observeAllSummaries().first() }
            }
        val fullPrNs =
            measureNanoTime {
                repeat(iterations) { homeCacheDao.observeActivePrs().first() }
            }
        val projectedPrNs =
            measureNanoTime {
                repeat(iterations) { homeCacheDao.observeActivePrSummaries().first() }
            }

        println(
            "Room projection benchmark ($iterations iterations): " +
                "repos SELECT*=${fullRepoNs / 1_000_000.0}ms (${fullRepoBytes}B) vs " +
                "projection=${projectedRepoNs / 1_000_000.0}ms (${projectedRepoBytes}B); " +
                "PRs SELECT*=${fullPrNs / 1_000_000.0}ms (${fullPrBytes}B) vs " +
                "projection=${projectedPrNs / 1_000_000.0}ms (${projectedPrBytes}B)",
        )

        assertTrue(
            "Expected observeAllSummaries (${projectedRepoNs}ns) to run faster than observeAll (${fullRepoNs}ns)",
            projectedRepoNs < fullRepoNs,
        )
        assertTrue(
            "Expected observeActivePrSummaries (${projectedPrNs}ns) to run faster than observeActivePrs " +
                "(${fullPrNs}ns)",
            projectedPrNs < fullPrNs,
        )
    }

    private fun measureCursorPayloadBytes(db: androidx.sqlite.db.SupportSQLiteDatabase, sql: String): Long {
        var totalBytes = 0L
        db.query(sql).use { cursor ->
            val columnCount = cursor.columnCount
            while (cursor.moveToNext()) {
                for (i in 0 until columnCount) {
                    totalBytes +=
                        when (cursor.getType(i)) {
                            android.database.Cursor.FIELD_TYPE_STRING ->
                                cursor
                                    .getString(i)
                                    ?.toByteArray(Charsets.UTF_8)
                                    ?.size
                                    ?.toLong() ?: 0L
                            android.database.Cursor.FIELD_TYPE_BLOB ->
                                cursor.getBlob(i)?.size?.toLong() ?: 0L
                            android.database.Cursor.FIELD_TYPE_INTEGER,
                            android.database.Cursor.FIELD_TYPE_FLOAT,
                            -> 8L
                            else -> 0L
                        }
                }
            }
        }
        return totalBytes
    }
}
