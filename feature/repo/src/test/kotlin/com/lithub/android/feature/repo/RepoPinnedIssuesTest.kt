package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.RepoSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class RepoPinnedIssuesTest {
    @Test
    fun shouldShowPinnedIssues_trueOnlyForUnfilteredOpenIssues() {
        assertTrue(shouldShowPinnedIssues("open", "", null, null))
        assertFalse(shouldShowPinnedIssues("closed", "", null, null))
        assertFalse(shouldShowPinnedIssues("open", "crash", null, null))
        assertFalse(shouldShowPinnedIssues("open", "", "bug", null))
        assertFalse(shouldShowPinnedIssues("open", "", null, "xihale"))
    }

    @Test
    fun loadIssues_fetchesPinnedIssuesOnOpenAndClearsOnClosedOrFilter() =
        runBlocking {
            val pinned =
                listOf(
                    sampleIssue(number = 1, title = "Welcome"),
                    sampleIssue(number = 2, title = "Roadmap"),
                )
            val openIssues = listOf(sampleIssue(number = 10, title = "Regular issue"))
            var pinnedCalls = 0
            val repo =
                createRepoProxy(
                    pinnedHandler = {
                        pinnedCalls++
                        Result.success(pinned)
                    },
                    issuesHandler = { Result.success(PagedResult(items = openIssues, page = 1, hasNextPage = false)) },
                )
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm =
                RepoViewModel(
                    repository = repo,
                    authRepository = createAuthProxy(),
                    downloadController = createDownloadControllerProxy(),
                    viewModelScope = scope,
                )
            val collector = scope.launch { vm.uiState.collect {} }
            try {
                vm.loadRepo("xihale", "lithub")
                vm.loadIssues(state = "open")
                awaitCondition {
                    !vm.uiState.value.issuesSheet.isLoading &&
                        vm.uiState.value.issuesSheet.pinnedIssues == pinned
                }

                assertEquals(1, pinnedCalls)
                assertEquals(pinned, vm.uiState.value.issuesSheet.pinnedIssues)
                assertEquals(openIssues, vm.uiState.value.issuesSheet.issues)

                vm.setIssuesFilter("closed")
                awaitCondition {
                    !vm.uiState.value.issuesSheet.isLoading &&
                        vm.uiState.value.issuesSheet.filterState == "closed"
                }
                assertEquals(1, pinnedCalls)
                assertTrue(
                    vm.uiState.value.issuesSheet.pinnedIssues
                        .isEmpty(),
                )

                vm.setIssuesFilter("open")
                awaitCondition {
                    !vm.uiState.value.issuesSheet.isLoading &&
                        vm.uiState.value.issuesSheet.pinnedIssues == pinned
                }
                assertEquals(2, pinnedCalls)
                assertEquals(pinned, vm.uiState.value.issuesSheet.pinnedIssues)

                vm.setIssuesLabelFilter("bug")
                awaitCondition {
                    !vm.uiState.value.issuesSheet.isLoading &&
                        vm.uiState.value.issuesSheet.labelFilter == "bug"
                }
                assertEquals(2, pinnedCalls)
                assertTrue(
                    vm.uiState.value.issuesSheet.pinnedIssues
                        .isEmpty(),
                )
            } finally {
                collector.cancel()
                scope.cancel()
            }
        }

    private suspend fun awaitCondition(predicate: () -> Boolean) {
        repeat(50) {
            if (predicate()) return
            delay(20)
        }
        assertTrue("Timed out waiting for RepoUiState condition", predicate())
    }

    private fun sampleIssue(
        number: Int,
        title: String,
    ): IssueSummary =
        IssueSummary(
            id = "I_$number",
            owner = "xihale",
            repo = "lithub",
            number = number,
            title = title,
            state = "OPEN",
            author = "xihale",
            commentsCount = 3,
        )

    private fun createAuthProxy(): AuthRepository {
        val authFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(
                    user = GitHubUser(login = "viewer", name = "Viewer", avatarUrl = ""),
                ),
            )
        return Proxy.newProxyInstance(
            AuthRepository::class.java.classLoader,
            arrayOf(AuthRepository::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getAuthState" -> authFlow
                else -> null
            }
        } as AuthRepository
    }

    private fun createDownloadControllerProxy(): FileDownloadController {
        val downloadsFlow = MutableStateFlow<List<DownloadTask>>(emptyList())
        return Proxy.newProxyInstance(
            FileDownloadController::class.java.classLoader,
            arrayOf(FileDownloadController::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "observeDownloads" -> downloadsFlow
                else -> null
            }
        } as FileDownloadController
    }

    private fun createRepoProxy(
        pinnedHandler: () -> Result<List<IssueSummary>>,
        issuesHandler: () -> Result<PagedResult<IssueSummary>>,
    ): LitHubRepository {
        val sampleRepo =
            RepoSummary(
                id = "1",
                owner = "xihale",
                name = "lithub",
                description = "",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFF7F52FF,
                starsCount = 10,
                forksCount = 2,
                openIssuesCount = 5,
                openPrsCount = 1,
            )
        val repoFlow = MutableStateFlow<RepoSummary?>(sampleRepo)
        return Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            when {
                method.name == "observeRepo" -> repoFlow
                method.name == "observeActivePullRequests" -> flowOf(emptyList<Any>())
                method.name == "getRepoOverview" -> sampleRepo
                method.name.startsWith("getRepoPinnedIssues") -> unboxResult(pinnedHandler())
                method.name.startsWith("getRepoIssuesPaged") -> unboxResult(issuesHandler())
                method.name.startsWith("searchRepoIssuesPaged") -> unboxResult(issuesHandler())
                method.returnType == Flow::class.java -> flowOf<Any>()
                method.returnType == Result::class.java -> unboxResult(Result.success(emptyList<Any>()))
                method.returnType == Boolean::class.javaPrimitiveType -> false
                method.returnType == Int::class.javaPrimitiveType -> 0
                method.returnType == Long::class.javaPrimitiveType -> 0L
                else -> null
            }
        } as LitHubRepository
    }

    private fun unboxResult(result: Result<*>): Any? {
        val valueField = Result::class.java.getDeclaredField("value")
        valueField.isAccessible = true
        return valueField.get(result)
    }
}
