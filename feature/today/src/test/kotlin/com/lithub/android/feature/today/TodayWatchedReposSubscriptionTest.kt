package com.lithub.android.feature.today

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class TodayWatchedReposSubscriptionTest {
    private fun createFakeRepository(
        watchedReposFlow: MutableStateFlow<List<String>>,
        watchedReposSubscriptions: AtomicInteger,
        saveGate: CompletableDeferred<Unit>,
        onSavedWatchedRepos: (List<String>) -> Unit,
    ): LitHubRepository {
        val emptyPrs = flowOf(emptyList<PullRequestDetail>())
        val emptyRepos = flowOf(emptyList<RepoSummary>())
        val emptyActivity = flowOf(emptyList<ActivityEvent>())
        val emptyFollowing = flowOf(emptyList<GitHubEventItem>())
        val defaultFeedPrefs = flowOf(FollowingFeedPreferences())
        val defaultFilter = flowOf(TrackedFilter.ASSIGNED)
        val defaultKind = flowOf(TrackedItemKind.ALL)
        val trackedWatched =
            watchedReposFlow.onStart {
                watchedReposSubscriptions.incrementAndGet()
            }

        return Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, args ->
            when (method.name) {
                "observeActivePullRequests" -> emptyPrs
                "observeAllRepos" -> emptyRepos
                "observePinnedRepoIds" -> flowOf(emptyList<String>())
                "observeActivityEvents" -> emptyActivity
                "observeSavedSearches" -> flowOf(emptyList<com.lithub.android.core.model.SavedSearch>())
                "observePinnedSavedSearches" -> flowOf(emptyList<com.lithub.android.core.model.SavedSearch>())
                "refreshPinnedSavedSearchCounts" -> Result.success(emptyMap<Long, Int>())
                "observeFollowingEvents" -> emptyFollowing
                "observeFollowingFeedPreferences" -> defaultFeedPrefs
                "observeTrackedWatchedRepos" -> trackedWatched
                "observeTrackedFilter" -> defaultFilter
                "observeTrackedKind" -> defaultKind
                "observeCachedTrackedItemsSnapshot" -> flowOf(null)
                "getCachedTrackedItemsSnapshot" -> null
                "saveTrackedWatchedRepos" -> {
                    @Suppress("UNCHECKED_CAST")
                    val repos = args[0] as List<String>

                    @Suppress("UNCHECKED_CAST")
                    val continuation = args[1] as kotlin.coroutines.Continuation<Unit>
                    val block: suspend () -> Unit = {
                        saveGate.await()
                        onSavedWatchedRepos(repos)
                    }

                    @Suppress("UNCHECKED_CAST")
                    val suspendFn = block as Function1<kotlin.coroutines.Continuation<Unit>, Any?>
                    suspendFn.invoke(continuation)
                }
                "fetchTrackedItems" -> Result.success(emptyList<Any>())
                "getReceivedEvents" -> Result.success(emptyList<GitHubEventItem>())
                "getReceivedEventsPaged" -> Result.success(emptyList<GitHubEventItem>())
                else -> throw UnsupportedOperationException("Unexpected call: ${method.name}")
            }
        } as LitHubRepository
    }

    @Test
    fun `observeTrackedWatchedRepos is collected once and stays in sync with local override`() =
        runBlocking {
            val executor = Executors.newSingleThreadExecutor { Thread(it, "today-vm-test") }
            val mainDispatcher = executor.asCoroutineDispatcher()
            val vmScope = CoroutineScope(SupervisorJob() + mainDispatcher)
            try {
                val persistedWatchedRepos = MutableStateFlow(listOf("xihale/lithub"))
                val subscriptions = AtomicInteger(0)
                val saveGate = CompletableDeferred<Unit>()
                val savedPersisted = CompletableDeferred<List<String>>()

                val repository =
                    createFakeRepository(
                        watchedReposFlow = persistedWatchedRepos,
                        watchedReposSubscriptions = subscriptions,
                        saveGate = saveGate,
                        onSavedWatchedRepos = { saved ->
                            persistedWatchedRepos.value = saved
                            savedPersisted.complete(saved)
                        },
                    )

                val viewModel =
                    TodayViewModel(
                        repository = repository,
                        customScope = vmScope,
                        ioDispatcher = mainDispatcher,
                        computeDispatcher = mainDispatcher,
                    )
                val expectedSaved = listOf("xihale/lithub", "kotlin/kotlinx.coroutines")

                suspend fun currentWatchedRepos() = withContext(mainDispatcher) { viewModel.currentTrackedWatchedRepos }

                // Collect uiState actively (which consumes effectiveWatchedReposFlow -> trackedWatchedReposSharedFlow)
                val uiStateCollector = launch(mainDispatcher) { viewModel.uiState.collect { } }

                withTimeout(5_000L) { viewModel.uiState.first { it.trackedWatchedRepos == listOf("xihale/lithub") } }
                assertEquals(1, subscriptions.get())
                assertEquals(listOf("xihale/lithub"), currentWatchedRepos())

                // Trigger saveWatchedRepos while persistence is suspended:
                // local override should take effect immediately.
                viewModel.saveWatchedRepos(expectedSaved)
                withTimeout(5_000L) { viewModel.uiState.first { it.trackedWatchedRepos == expectedSaved } }
                assertEquals(expectedSaved, currentWatchedRepos())

                // Stale upstream emission while override is active must NOT clobber currentTrackedWatchedRepos.
                persistedWatchedRepos.value = listOf("stale/repo")
                assertEquals(expectedSaved, currentWatchedRepos())

                // Release saveGate so persistence completes and localWatchedReposOverride resets to null.
                saveGate.complete(Unit)
                assertEquals(expectedSaved, withTimeout(5_000L) { savedPersisted.await() })
                // Drain mainDispatcher so saveWatchedRepos finishes resetting localWatchedReposOverride to null.
                withContext(mainDispatcher) {}

                // Subsequent upstream emission after override clears should sync currentTrackedWatchedRepos.
                persistedWatchedRepos.value = listOf("org/after-save")
                withTimeout(5_000L) { viewModel.uiState.first { it.trackedWatchedRepos == listOf("org/after-save") } }
                assertEquals(listOf("org/after-save"), currentWatchedRepos())

                // Upstream observeTrackedWatchedRepos must still have been subscribed to only once.
                assertEquals(1, subscriptions.get())

                uiStateCollector.cancel()
            } finally {
                vmScope.cancel()
                mainDispatcher.close()
                executor.shutdownNow()
            }
        }
}
