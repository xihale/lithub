package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.OfflineActionQueuedEvent
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class RepoOfflineStarFeedbackTest {
    private class TestHarness(
        initialStarred: Boolean = false,
        initialStarsCount: Int = 10,
        private val onToggleStar: () -> Unit = {},
        private val onSetRepoStarred: (Boolean) -> Result<Boolean> = { Result.success(it) },
    ) {
        val sampleRepo =
            RepoSummary(
                id = "xihale/lithub",
                owner = "xihale",
                name = "lithub",
                description = "Native Android GitHub client",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFFA97BFFL,
                starsCount = initialStarsCount,
                forksCount = 2,
                openIssuesCount = 1,
                openPrsCount = 1,
                defaultBranch = "main",
                isStarred = initialStarred,
                isPinned = false,
                isPrivate = false,
                updatedAtRelative = "just now",
                readmePreview = "",
            )
        val repoFlow = MutableStateFlow<RepoSummary?>(sampleRepo)
        val prsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
        val authFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(GitHubUser(login = "viewer", name = "Viewer", avatarUrl = "")),
            )
        val downloadsFlow = MutableStateFlow<List<DownloadTask>>(emptyList())
        val queuedEventsFlow = MutableSharedFlow<OfflineActionQueuedEvent>(extraBufferCapacity = 8)

        private fun unboxResult(result: Result<*>): Any? {
            val valueField = Result::class.java.getDeclaredField("value")
            valueField.isAccessible = true
            return valueField.get(result)
        }

        private val proxyRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, args ->
                when {
                    method.name == "observeRepo" -> repoFlow
                    method.name == "observeActivePullRequests" -> prsFlow
                    method.name == "observeOfflineActionQueuedEvents" -> queuedEventsFlow
                    method.name == "getRepoOverview" -> sampleRepo
                    method.name.startsWith("setRepoStarred") -> {
                        val starred = args[2] as Boolean
                        unboxResult(onSetRepoStarred(starred))
                    }
                    method.returnType == Flow::class.java -> flowOf<Any>()
                    method.returnType == Result::class.java -> unboxResult(Result.success(emptyList<Any>()))
                    method.returnType == Boolean::class.javaPrimitiveType -> false
                    method.returnType == Int::class.javaPrimitiveType -> 0
                    else -> null
                }
            } as LitHubRepository

        val repository: LitHubRepository =
            object : LitHubRepository by proxyRepo {
                override suspend fun toggleStar(
                    owner: String,
                    name: String,
                ) {
                    onToggleStar()
                }
            }

        val authRepository: AuthRepository =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, method, _ ->
                if (method.name == "getAuthState") authFlow else null
            } as AuthRepository

        val downloadController: FileDownloadController =
            Proxy.newProxyInstance(
                FileDownloadController::class.java.classLoader,
                arrayOf(FileDownloadController::class.java),
            ) { _, method, _ ->
                if (method.name == "observeDownloads") downloadsFlow else null
            } as FileDownloadController

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel =
            RepoViewModel(
                repository = repository,
                authRepository = authRepository,
                downloadController = downloadController,
                viewModelScope = scope,
            )
        private val collector = scope.launch { viewModel.overviewState.collect {} }

        suspend fun awaitState(predicate: (RepoOverviewUiState) -> Boolean) {
            repeat(50) {
                if (predicate(viewModel.overviewState.value)) return
                delay(20)
            }
        }

        fun close() {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `toggleStar offline preserves optimistic star state and emits queued notice`() =
        runBlocking {
            val harness =
                TestHarness(
                    initialStarred = false,
                    initialStarsCount = 10,
                    onToggleStar = {
                        throw OfflineActionQueuedException(
                            actionType = OfflinePendingAction.ACTION_STAR_REPO,
                            isTimeout = false,
                        )
                    },
                )
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.toggleStar()
                harness.awaitState { it.transientNotice != null }

                assertTrue(
                    harness.viewModel.overviewState.value.repo
                        ?.isStarred == true,
                )
                assertEquals(
                    11,
                    harness.viewModel.overviewState.value.repo
                        ?.starsCount,
                )
                assertTrue(
                    harness.viewModel.overviewState.value.transientNotice
                        ?.contains("queued", ignoreCase = true) == true,
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `queued star event from setRepoStarred emits queued notice while keeping optimistic state`() =
        runBlocking {
            lateinit var harness: TestHarness
            harness =
                TestHarness(
                    initialStarred = true,
                    initialStarsCount = 10,
                    onSetRepoStarred = { starred ->
                        harness.queuedEventsFlow.tryEmit(
                            OfflineActionQueuedEvent(
                                actionType = OfflinePendingAction.ACTION_STAR_REPO,
                                targetKey = "xihale/lithub",
                                isTimeout = false,
                            ),
                        )
                        Result.success(starred)
                    },
                )
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo?.isStarred == true }

                harness.viewModel.unstarRepo()
                harness.awaitState { it.transientNotice != null }

                assertFalse(
                    harness.viewModel.overviewState.value.repo
                        ?.isStarred == true,
                )
                assertEquals(
                    9,
                    harness.viewModel.overviewState.value.repo
                        ?.starsCount,
                )
                assertTrue(
                    harness.viewModel.overviewState.value.transientNotice
                        ?.contains("queued", ignoreCase = true) == true,
                )
            } finally {
                harness.close()
            }
        }
}
