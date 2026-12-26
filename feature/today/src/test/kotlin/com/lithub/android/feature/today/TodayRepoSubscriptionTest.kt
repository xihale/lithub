package com.lithub.android.feature.today

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class TodayRepoSubscriptionTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun todayViewModel_subscribesToObserveAllReposOnceAndPreservesPinnedOrder() =
        runBlocking {
            val allReposState =
                MutableStateFlow(
                    listOf(
                        sampleRepo(id = "1", name = "alpha", stars = 300),
                        sampleRepo(id = "2", name = "beta", stars = 200),
                        sampleRepo(id = "3", name = "gamma", stars = 100),
                    ),
                )
            val pinnedIdsState = MutableStateFlow(listOf("3", "1"))

            val observeAllReposCalls = AtomicInteger(0)
            val observeAllReposSubscriptions = AtomicInteger(0)

            val repo =
                Proxy.newProxyInstance(
                    LitHubRepository::class.java.classLoader,
                    arrayOf(LitHubRepository::class.java),
                ) { _, method, _ ->
                    when (method.name) {
                        "observeAllRepos" -> {
                            observeAllReposCalls.incrementAndGet()
                            allReposState.onStart { observeAllReposSubscriptions.incrementAndGet() }
                        }
                        "observePinnedRepoIds" -> pinnedIdsState
                        "observeActivePullRequests" -> flowOf(emptyList<PullRequestDetail>())
                        "observeActivityEvents" -> flowOf(emptyList<ActivityEvent>())
                        "observeSavedSearches" -> flowOf(emptyList<com.lithub.android.core.model.SavedSearch>())
                        "observePinnedSavedSearches" -> flowOf(emptyList<com.lithub.android.core.model.SavedSearch>())
                        "refreshPinnedSavedSearchCounts" -> Result.success(emptyMap<Long, Int>())
                        "observeFollowingEvents" -> flowOf(emptyList<GitHubEventItem>())
                        "observeFollowingFeedPreferences" -> flowOf(FollowingFeedPreferences())
                        "observeTrackedWatchedRepos" -> flowOf(emptyList<String>())
                        "observeTrackedFilter" -> flowOf(TrackedFilter.ASSIGNED)
                        "observeTrackedKind" -> flowOf(TrackedItemKind.ALL)
                        "observeCachedTrackedItemsSnapshot" -> flowOf(null)
                        "observeManualTrackedItems" -> flowOf(emptyList<Any>())
                        "fetchFollowingEvents" -> Result.success(emptyList<GitHubEventItem>())
                        "fetchTrackedItems" -> Result.success(emptyList<Any>())
                        else -> throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
                    }
                } as LitHubRepository

            val viewModel = TodayViewModel(repository = repo)
            val state = viewModel.uiState.first { it.allRepos.size == 3 }

            assertEquals(1, observeAllReposCalls.get())
            assertEquals(1, observeAllReposSubscriptions.get())
            assertEquals(listOf("3", "1"), state.pinnedRepos.map { it.id })
            assertTrue(state.pinnedRepos.all { it.isPinned })
            assertEquals(listOf("3", "1"), state.displayRepos.map { it.id })
            assertTrue(state.isUsingPinnedRepos)
            assertEquals(listOf("1", "2", "3"), state.allRepos.map { it.id })
        }

    private fun sampleRepo(
        id: String,
        name: String,
        stars: Int,
    ): RepoSummary =
        RepoSummary(
            id = id,
            owner = "xihale",
            name = name,
            description = "desc",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFFA97BFFL,
            starsCount = stars,
            forksCount = 1,
            openIssuesCount = 0,
            openPrsCount = 0,
            isPinned = false,
            readmePreview = "",
        )
}
