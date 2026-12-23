package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PullRequestReviewThread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class DiffReviewViewModelTest {

    private fun sampleFile(path: String) = DiffFile(
        path = path,
        fileName = path.substringAfterLast('/'),
        status = "modified",
        additions = 4,
        deletions = 1,
        hunks = emptyList(),
    )

    private fun createHarness(
        observedDiffFiles: List<DiffFile> = emptyList(),
        pagedResult: Result<PagedResult<DiffFile>> = Result.success(
            PagedResult(items = emptyList(), page = 1, hasNextPage = false),
        ),
        fallbackFiles: List<DiffFile> = emptyList(),
    ): TestHarness {
        val repo = FakeDiffRepository(
            observedDiffFiles = observedDiffFiles,
            pagedResult = pagedResult,
            fallbackFiles = fallbackFiles,
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(
            repository = repo,
            customScope = scope,
            computeDispatcher = Dispatchers.Unconfined,
        )
        val collector = scope.launch { vm.uiState.collect {} }
        return TestHarness(repo, vm, scope, collector)
    }

    @Test
    fun pagedFilesFailure_andEmptyFallback_setsErrorLoadState_andRetryRecovers() {
        val harness = createHarness(
            pagedResult = Result.failure(SocketTimeoutException("timeout")),
            fallbackFiles = emptyList(),
        )
        try {
            harness.viewModel.bind("xihale/lithub", 412)

            val failed = harness.viewModel.uiState.value
            assertFalse(failed.isLoading)
            assertEquals("Request timed out. Try again.", failed.errorMessage)
            assertEquals(LoadState.Error("Request timed out. Try again."), failed.loadState)
            assertTrue(failed.files.isEmpty())

            val loadedFile = sampleFile("feature/pr/DiffReviewScreen.kt")
            harness.repo.pagedResult = Result.success(
                PagedResult(items = listOf(loadedFile), page = 1, hasNextPage = false),
            )
            harness.viewModel.retry()

            val recovered = harness.viewModel.uiState.value
            assertNull(recovered.errorMessage)
            assertTrue(recovered.loadState is LoadState.Content)
            assertEquals(listOf(loadedFile), recovered.files)
        } finally {
            harness.close()
        }
    }

    @Test
    fun pagedFilesFailure_withCachedFallbackFiles_setsStaleContentAndPreservesFiles() {
        val cachedFile = sampleFile("core/model/LoadState.kt")
        val harness = createHarness(
            pagedResult = Result.failure(UnknownHostException("api.github.com")),
            fallbackFiles = listOf(cachedFile),
        )
        try {
            harness.viewModel.bind("xihale/lithub", 408)

            val state = harness.viewModel.uiState.value
            assertFalse(state.isLoading)
            assertEquals("No internet connection.", state.errorMessage)
            assertTrue(state.loadState is LoadState.StaleContent)
            val stale = state.loadState as LoadState.StaleContent
            assertEquals(listOf(cachedFile), stale.data)
            assertEquals("No internet connection.", stale.errorMessage)
            assertEquals(listOf(cachedFile), state.files)
        } finally {
            harness.close()
        }
    }

    @Test
    fun pagedFilesSuccess_withEmptyList_setsEmptyLoadState() {
        val harness = createHarness(
            pagedResult = Result.success(PagedResult(items = emptyList(), page = 1, hasNextPage = false)),
        )
        try {
            harness.viewModel.bind("xihale/lithub", 100)

            val state = harness.viewModel.uiState.value
            assertFalse(state.isLoading)
            assertNull(state.errorMessage)
            assertEquals(LoadState.Empty, state.loadState)
        } finally {
            harness.close()
        }
    }

    private class TestHarness(
        val repo: FakeDiffRepository,
        val viewModel: DiffReviewViewModel,
        val scope: CoroutineScope,
        val collector: Job,
    ) {
        fun close() {
            collector.cancel()
            scope.cancel()
        }
    }

    private class FakeDiffRepository(
        observedDiffFiles: List<DiffFile>,
        var pagedResult: Result<PagedResult<DiffFile>>,
        var fallbackFiles: List<DiffFile>,
    ) : LitHubRepository by unimplementedRepo {
        private val observedFlow = MutableStateFlow(observedDiffFiles)

        override fun observeDiffFiles(repoFullName: String, prNumber: Int): Flow<List<DiffFile>> = observedFlow

        override suspend fun getPullRequestFilesPaged(
            repoFullName: String,
            prNumber: Int,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<DiffFile>> = pagedResult

        override suspend fun getDiffFiles(repoFullName: String, prNumber: Int): List<DiffFile> = fallbackFiles

        override suspend fun getPullRequestCommits(
            repoFullName: String,
            prNumber: Int,
        ): Result<List<CommitSummary>> = Result.success(emptyList())

        override suspend fun getPullRequestReviewThreads(
            owner: String,
            repo: String,
            prNumber: Int,
        ): Result<List<PullRequestReviewThread>> = Result.success(emptyList())
    }

    companion object {
        private val unimplementedRepo: LitHubRepository = Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            error("Unexpected call to LitHubRepository.${method.name}")
        } as LitHubRepository
    }
}
