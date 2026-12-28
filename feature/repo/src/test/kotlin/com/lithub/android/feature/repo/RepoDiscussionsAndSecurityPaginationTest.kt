package com.lithub.android.feature.repo

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CursorPagedResult
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.DiscussionSummary
import com.lithub.android.core.model.SecurityAlertItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class RepoDiscussionsAndSecurityPaginationTest {
    private fun createScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Test
    fun discussions_loadMoreAppendsDedupsRecoversAndResetsOnCategorySwitch() {
        var failNextCursorFetch = false
        val repo =
            createDiscussionsPaginationRepo(
                shouldFailCursor = {
                    if (failNextCursorFetch) {
                        failNextCursorFetch = false
                        true
                    } else {
                        false
                    }
                },
            )
        val scope = createScope()
        try {
            val vm = RepoDiscussionsViewModel(repo, scope)
            vm.bind("octocat", "hello")

            val initial = vm.uiState.value
            assertEquals(listOf("D_1", "D_2"), initial.discussions.map { it.id })
            assertTrue(initial.hasMore)
            assertEquals("cursor_1", initial.nextCursor)
            assertFalse(initial.hasLoadedAdditionalPage)

            failNextCursorFetch = true
            vm.loadMoreDiscussions()
            val failed = vm.uiState.value
            assertNotNull(failed.loadMoreError)
            assertFalse(failed.isLoadingMore)
            assertTrue(failed.hasMore)
            assertEquals(listOf("D_1", "D_2"), failed.discussions.map { it.id })

            vm.loadMoreDiscussions()
            val loadedPage2 = vm.uiState.value
            assertNull(loadedPage2.loadMoreError)
            assertFalse(loadedPage2.hasMore)
            assertTrue(loadedPage2.hasLoadedAdditionalPage)
            assertEquals(listOf("D_1", "D_2", "D_3"), loadedPage2.discussions.map { it.id })

            vm.selectCategory("DIC_2")
            val switched = vm.uiState.value
            assertEquals("DIC_2", switched.selectedCategoryId)
            assertEquals(listOf("D_IDEA"), switched.discussions.map { it.id })
            assertFalse(switched.hasMore)
            assertFalse(switched.hasLoadedAdditionalPage)
            assertNull(switched.nextCursor)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun securityAlerts_loadMoreAppendsDedupsSortsBySeverityAndRecoversOnRetry() =
        runBlocking {
            var failNextCursorFetch = false
            val repo =
                createAlertsPaginationRepo(
                    shouldFailCursor = {
                        if (failNextCursorFetch) {
                            failNextCursorFetch = false
                            true
                        } else {
                            false
                        }
                    },
                )
            val scope = createScope()
            try {
                val vm = RepoSecurityViewModel(repo, scope)
                vm.bind("octocat", "hello")

                val initial = withTimeout(2_000) { vm.uiState.first { it.hasLoaded && !it.isLoading } }
                assertEquals(listOf(12, 10), initial.alerts.map { it.number })
                assertTrue(initial.hasMore)
                assertEquals("alert_cursor_1", initial.nextCursor)
                assertFalse(initial.hasLoadedAdditionalPage)

                failNextCursorFetch = true
                vm.loadMore()
                val failed = withTimeout(2_000) { vm.uiState.first { !it.isLoadingMore && it.loadMoreError != null } }
                assertTrue(failed.hasMore)
                assertEquals(listOf(12, 10), failed.alerts.map { it.number })

                vm.loadMore()
                val loadedPage2 =
                    withTimeout(2_000) { vm.uiState.first { !it.isLoadingMore && it.hasLoadedAdditionalPage } }
                assertNull(loadedPage2.loadMoreError)
                assertFalse(loadedPage2.hasMore)
                assertEquals(listOf(5, 20, 12, 10), loadedPage2.alerts.map { it.number })

                vm.refresh()
                val refreshed =
                    withTimeout(2_000) { vm.uiState.first { !it.isRefreshing && !it.hasLoadedAdditionalPage } }
                assertEquals(listOf(12, 10), refreshed.alerts.map { it.number })
                assertTrue(refreshed.hasMore)
            } finally {
                scope.cancel()
            }
        }

    private fun createDiscussionsPaginationRepo(shouldFailCursor: () -> Boolean): LitHubRepository =
        fakeRepository(
            onGetCategories = {
                Result.success(
                    listOf(
                        DiscussionCategory(id = "DIC_1", name = "Q&A"),
                        DiscussionCategory(id = "DIC_2", name = "Ideas"),
                    ),
                )
            },
            onGetDiscussions = { categoryId, after ->
                when {
                    after != null && shouldFailCursor() -> Result.failure(IOException("transient error"))
                    categoryId == "DIC_2" ->
                        Result.success(
                            CursorPagedResult(
                                items = listOf(sampleDiscussion(id = "D_IDEA", number = 99)),
                                hasNextPage = false,
                                endCursor = null,
                            ),
                        )
                    after == null ->
                        Result.success(
                            CursorPagedResult(
                                items =
                                    listOf(
                                        sampleDiscussion(id = "D_1", number = 1),
                                        sampleDiscussion(id = "D_2", number = 2),
                                    ),
                                hasNextPage = true,
                                endCursor = "cursor_1",
                            ),
                        )
                    else ->
                        Result.success(
                            CursorPagedResult(
                                items =
                                    listOf(
                                        sampleDiscussion(id = "D_2", number = 2),
                                        sampleDiscussion(id = "D_3", number = 3),
                                    ),
                                hasNextPage = false,
                                endCursor = "cursor_2",
                            ),
                        )
                }
            },
        )

    private fun createAlertsPaginationRepo(shouldFailCursor: () -> Boolean): LitHubRepository =
        fakeRepository(
            onGetDependabotAlerts = { after ->
                when {
                    after != null && shouldFailCursor() -> Result.failure(IOException("network error"))
                    after == null ->
                        Result.success(
                            CursorPagedResult(
                                items =
                                    listOf(
                                        sampleAlert(number = 10, severity = "medium"),
                                        sampleAlert(number = 12, severity = "high"),
                                    ),
                                hasNextPage = true,
                                endCursor = "alert_cursor_1",
                            ),
                        )
                    else ->
                        Result.success(
                            CursorPagedResult(
                                items =
                                    listOf(
                                        sampleAlert(number = 12, severity = "high"),
                                        sampleAlert(number = 5, severity = "critical"),
                                        sampleAlert(number = 20, severity = "high"),
                                    ),
                                hasNextPage = false,
                                endCursor = null,
                            ),
                        )
                }
            },
        )

    private fun sampleDiscussion(
        id: String,
        number: Int,
    ) = DiscussionSummary(
        id = id,
        number = number,
        title = "Discussion #$number",
        authorLogin = "octocat",
        categoryName = "Q&A",
        createdAt = "2026-01-01T00:00:00Z",
        updatedAt = "2026-01-01T00:00:00Z",
    )

    private fun sampleAlert(
        number: Int,
        severity: String,
    ) = SecurityAlertItem(
        number = number,
        packageName = "pkg-$number",
        severity = severity,
        summary = "Alert #$number",
        state = "open",
    )

    private fun fakeRepository(
        onGetCategories: () -> Result<List<DiscussionCategory>> = { Result.success(emptyList()) },
        onGetDiscussions: (String?, String?) -> Result<CursorPagedResult<DiscussionSummary>> = { _, _ ->
            Result.success(CursorPagedResult(emptyList(), hasNextPage = false))
        },
        onGetDependabotAlerts: (after: String?) -> Result<CursorPagedResult<SecurityAlertItem>> = { _ ->
            Result.success(CursorPagedResult(emptyList(), hasNextPage = false))
        },
    ): LitHubRepository {
        val delegate =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected LitHubRepository call: ${method.name}")
            } as LitHubRepository
        return object : LitHubRepository by delegate {
            override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

            override fun observeSavedReplies() =
                kotlinx.coroutines.flow.MutableStateFlow(emptyList<com.lithub.android.core.model.SavedReply>())

            override suspend fun getRepoDiscussionCategories(
                owner: String,
                repo: String,
            ): Result<List<DiscussionCategory>> = onGetCategories()

            override suspend fun getRepoDiscussions(
                owner: String,
                repo: String,
                categoryId: String?,
                pageSize: Int,
                after: String?,
            ): Result<CursorPagedResult<DiscussionSummary>> = onGetDiscussions(categoryId, after)

            override suspend fun getDependabotAlerts(
                owner: String,
                repo: String,
                after: String?,
                perPage: Int,
            ): Result<CursorPagedResult<SecurityAlertItem>> = onGetDependabotAlerts(after)
        }
    }
}
