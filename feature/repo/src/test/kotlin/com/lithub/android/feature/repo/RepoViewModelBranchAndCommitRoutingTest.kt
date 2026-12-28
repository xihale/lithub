package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import kotlin.system.measureTimeMillis

@Suppress("LargeClass")
class RepoViewModelBranchAndCommitRoutingTest {
    private class TestHarness(
        viewerCanPush: Boolean = true,
        val directoryHandler: (path: String, ref: String?) -> Result<List<RepoContentItem>> = { _, _ ->
            Result.success(emptyList())
        },
        val fileHandler: (path: String, ref: String?) -> Result<CodeFile> = { path, ref ->
            Result.success(
                CodeFile(
                    repoFullName = "xihale/lithub",
                    path = path,
                    branch = ref ?: "main",
                    language = "Kotlin",
                    lines = listOf("fun main() {}"),
                ),
            )
        },
        val commitsHandler: (branch: String?) -> Result<PagedResult<CommitSummary>> = { branch ->
            Result.success(
                PagedResult(
                    items =
                        listOf(
                            CommitSummary(
                                sha = "abc1234567890",
                                shortSha = "abc1234",
                                messageHeadline = "Commit on ${branch.orEmpty()}",
                                authorName = "Alice",
                                authorLogin = "alice",
                                authoredAt = "2026-01-01T00:00:00Z",
                            ),
                        ),
                    page = 1,
                    hasNextPage = false,
                ),
            )
        },
        val commitDetailHandler: (sha: String) -> Result<CommitDetail> = { sha ->
            Result.success(
                CommitDetail(
                    summary =
                        CommitSummary(
                            sha = sha,
                            shortSha = sha.take(7),
                            messageHeadline = "Detail for $sha",
                            authorName = "Alice",
                            authorLogin = "alice",
                            authoredAt = "2026-01-01T00:00:00Z",
                        ),
                    additions = 3,
                    deletions = 1,
                    files = emptyList(),
                ),
            )
        },
        val branchesHandler: () -> Result<List<RepoBranchItem>> = { Result.success(emptyList()) },
        val tagsHandler: () -> Result<List<RepoBranchItem>> = { Result.success(emptyList()) },
        val releasesHandler: () -> Result<PagedResult<ReleaseItem>> = {
            Result.success(
                PagedResult(
                    items =
                        listOf(
                            ReleaseItem(id = "3", tagName = "v2.0.0-beta.1", name = "Beta", isPrerelease = true),
                            ReleaseItem(id = "2", tagName = "v1.5.0", name = "v1.5.0"),
                            ReleaseItem(id = "1", tagName = "v1.4.0", name = "v1.4.0"),
                        ),
                    page = 1,
                    hasNextPage = false,
                ),
            )
        },
    ) {
        val sampleRepo =
            RepoSummary(
                id = "1",
                owner = "xihale",
                name = "lithub",
                description = "LitHub Android client",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFFA97BFF,
                starsCount = 10,
                forksCount = 2,
                openIssuesCount = 1,
                openPrsCount = 0,
                defaultBranch = "main",
                readmePreview = "# LitHub",
                viewerCanPush = viewerCanPush,
            )

        val repoFlow = MutableStateFlow<RepoSummary?>(sampleRepo)
        val prsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
        val authFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(
                    user = GitHubUser(login = "viewer", name = "Viewer", avatarUrl = ""),
                ),
            )
        val downloadsFlow = MutableStateFlow<List<DownloadTask>>(emptyList())
        var overviewHandler: suspend (includeReadme: Boolean) -> RepoSummary? = { null }
        var readmeHandler: suspend (ref: String?) -> Result<String?> = { ref ->
            Result.success("# README on ${ref ?: "main"}")
        }
        var fileCommitsHandler: (path: String, ref: String?, page: Int) -> Result<PagedResult<CommitSummary>> =
            { path, ref, page ->
                Result.success(
                    PagedResult(
                        items =
                            listOf(
                                CommitSummary(
                                    sha = "file${page}234567890",
                                    shortSha = "file${page}23",
                                    messageHeadline = "File commit for $path on ${ref.orEmpty()} (p$page)",
                                    authorName = "Alice",
                                    authorLogin = "alice",
                                    authoredAt = "2026-01-01T00:00:00Z",
                                ),
                            ),
                        page = page,
                        hasNextPage = false,
                    ),
                )
            }

        val directoryCalls = mutableListOf<Pair<String, String?>>()
        val fileCalls = mutableListOf<Pair<String, String?>>()
        val readmeCalls = mutableListOf<String?>()
        val overviewIncludeReadmeCalls = mutableListOf<Boolean>()
        val commitsCalls = mutableListOf<String?>()
        val fileCommitsCalls = mutableListOf<Triple<String, String?, Int>>()
        var branchesCallCount = 0
        var tagsCallCount = 0

        private fun unboxResult(result: Result<*>): Any? {
            val valueField = Result::class.java.getDeclaredField("value")
            valueField.isAccessible = true
            return valueField.get(result)
        }

        private val proxyRepository: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, args ->
                val name = method.name
                when {
                    name == "observeRepo" -> repoFlow
                    name == "observeActivePullRequests" -> prsFlow
                    name == "getRepoOverview" -> sampleRepo
                    name.startsWith("getRepoDirectoryContents") -> {
                        val path = args[2] as String
                        val ref = args[3] as String?
                        directoryCalls += path to ref
                        unboxResult(directoryHandler(path, ref))
                    }
                    name.startsWith("getRepoFileContent") -> {
                        val path = args[2] as String
                        val ref = args[3] as String?
                        fileCalls += path to ref
                        unboxResult(fileHandler(path, ref))
                    }
                    name.startsWith("getRepoBranches") -> {
                        branchesCallCount++
                        unboxResult(branchesHandler())
                    }
                    name.startsWith("getRepoTags") -> {
                        tagsCallCount++
                        unboxResult(tagsHandler())
                    }
                    name.startsWith("getRepoCommitsPaged") -> {
                        val branch = args[2] as String?
                        commitsCalls += branch
                        unboxResult(commitsHandler(branch))
                    }
                    name.startsWith("getRepoFileCommitsPaged") -> {
                        val path = args[2] as String
                        val ref = args[3] as String?
                        val page = args[4] as Int
                        fileCommitsCalls += Triple(path, ref, page)
                        unboxResult(fileCommitsHandler(path, ref, page))
                    }
                    name.startsWith("getCommitDetail") -> {
                        val sha = args[2] as String
                        unboxResult(commitDetailHandler(sha))
                    }
                    name.startsWith("getRepoReleasesPaged") -> {
                        unboxResult(releasesHandler())
                    }
                    name.startsWith("getRepoForksPaged") -> {
                        unboxResult(
                            Result.success(
                                PagedResult<RepoSummary>(
                                    items = emptyList(),
                                    page = 1,
                                    hasNextPage = false,
                                ),
                            ),
                        )
                    }
                    else ->
                        when (method.returnType) {
                            Flow::class.java -> flowOf<Any>()
                            Result::class.java -> unboxResult(Result.success(emptyList<Any>()))
                            Boolean::class.javaPrimitiveType -> false
                            Int::class.javaPrimitiveType -> 0
                            else -> null
                        }
                }
            } as LitHubRepository

        val repository: LitHubRepository =
            object : LitHubRepository by proxyRepository {
                override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

                override suspend fun getRepoOverview(
                    owner: String,
                    name: String,
                ): RepoSummary? {
                    overviewIncludeReadmeCalls += true
                    return overviewHandler(true) ?: sampleRepo
                }

                override suspend fun getRepoOverview(
                    owner: String,
                    name: String,
                    includeReadme: Boolean,
                ): RepoSummary? {
                    overviewIncludeReadmeCalls += includeReadme
                    return overviewHandler(includeReadme) ?: sampleRepo
                }

                override suspend fun getRepoReadme(
                    owner: String,
                    name: String,
                    ref: String?,
                ): Result<String?> {
                    readmeCalls += ref
                    return readmeHandler(ref)
                }
            }

        val authRepository: AuthRepository =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "getAuthState" -> authFlow
                    else -> null
                }
            } as AuthRepository

        val downloadController: FileDownloadController =
            Proxy.newProxyInstance(
                FileDownloadController::class.java.classLoader,
                arrayOf(FileDownloadController::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "observeDownloads" -> downloadsFlow
                    else -> null
                }
            } as FileDownloadController

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel =
            RepoViewModel(
                repository = repository,
                authRepository = authRepository,
                downloadController = downloadController,
                viewModelScope = scope,
            )
        private val collector = scope.launch { viewModel.uiState.collect {} }

        suspend fun awaitState(predicate: (RepoUiState) -> Boolean) {
            repeat(50) {
                if (predicate(viewModel.uiState.value)) return
                delay(20)
            }
        }

        fun close() {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `selectBranch reloads active CODE directory on selected branch`() =
        runBlocking {
            val harness =
                TestHarness(
                    directoryHandler = { path, ref ->
                        Result.success(
                            listOf(
                                RepoContentItem(
                                    name = "FileOn_$ref.kt",
                                    path = if (path.isEmpty()) "FileOn_$ref.kt" else "$path/FileOn_$ref.kt",
                                    type = "file",
                                ),
                            ),
                        )
                    },
                )
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.openCodeBrowser(initialPath = "feature/repo")
                harness.awaitState {
                    it.activeSubpage == RepoActiveSubpage.CODE &&
                        it.codeBrowser.currentPath == "feature/repo" &&
                        it.codeBrowser.entries.isNotEmpty()
                }

                harness.viewModel.selectBranch("release/v2")
                harness.awaitState {
                    it.activeBranch == "release/v2" &&
                        it.codeBrowser.entries
                            .firstOrNull()
                            ?.name == "FileOn_release/v2.kt"
                }

                assertEquals("release/v2", harness.viewModel.uiState.value.activeBranch)
                assertEquals("feature/repo", harness.viewModel.uiState.value.codeBrowser.currentPath)
                assertEquals(
                    "FileOn_release/v2.kt",
                    harness.viewModel.uiState.value.codeBrowser.entries
                        .first()
                        .name,
                )
                assertNull(harness.viewModel.uiState.value.transientNotice)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `selectBranch falls back to root with snackbar notice when current path is missing`() =
        runBlocking {
            val harness =
                TestHarness(
                    directoryHandler = { path, ref ->
                        if (ref == "legacy" && path == "feature/repo") {
                            Result.failure(RuntimeException("HTTP 404 Not Found"))
                        } else {
                            Result.success(
                                listOf(
                                    RepoContentItem(
                                        name = if (path.isEmpty()) "README.md" else "RepoCodeScreen.kt",
                                        path = if (path.isEmpty()) "README.md" else "$path/RepoCodeScreen.kt",
                                        type = "file",
                                    ),
                                ),
                            )
                        }
                    },
                )
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.openCodeBrowser(initialPath = "feature/repo")
                harness.awaitState {
                    it.codeBrowser.currentPath == "feature/repo" && it.codeBrowser.entries.isNotEmpty()
                }

                harness.viewModel.selectBranch("legacy")
                harness.awaitState {
                    it.activeBranch == "legacy" &&
                        it.codeBrowser.currentPath == "" &&
                        it.codeBrowser.entries
                            .firstOrNull()
                            ?.name == "README.md"
                }

                assertEquals("", harness.viewModel.uiState.value.codeBrowser.currentPath)
                assertEquals(
                    "README.md",
                    harness.viewModel.uiState.value.codeBrowser.entries
                        .first()
                        .name,
                )
                val notice = harness.viewModel.uiState.value.transientNotice
                assertNotNull(notice)
                assertTrue(notice!!.contains("feature/repo"))
                assertTrue(notice.contains("legacy"))

                harness.viewModel.consumeTransientNotice()
                harness.awaitState { it.transientNotice == null }
                assertNull(harness.viewModel.uiState.value.transientNotice)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `selectBranch reloads COMMITS list when commits subpage is active`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.openCommitsSheet()
                harness.awaitState {
                    it.activeSubpage == RepoActiveSubpage.COMMITS &&
                        it.commitsSheet.loadedBranch == "main"
                }

                harness.viewModel.selectBranch("dev")
                harness.awaitState {
                    it.activeBranch == "dev" &&
                        it.commitsSheet.loadedBranch == "dev"
                }

                assertEquals("dev", harness.viewModel.uiState.value.commitsSheet.loadedBranch)
                assertEquals(
                    "Commit on dev",
                    harness.viewModel.uiState.value.commitsSheet.commits
                        .first()
                        .messageHeadline,
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `openCommitDetail from CODE opens commit detail and closeCommitDetail returns to open file`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.openCodeFile("feature/repo/RepoCodeScreen.kt")
                harness.awaitState {
                    it.activeSubpage == RepoActiveSubpage.CODE &&
                        it.codeBrowser.selectedFile?.path == "feature/repo/RepoCodeScreen.kt"
                }

                harness.viewModel.openCommitDetail(
                    sha = "deadbeef1234567",
                    returnSubpage = RepoActiveSubpage.CODE,
                )
                harness.awaitState {
                    it.activeSubpage == RepoActiveSubpage.COMMITS &&
                        it.commitsSheet.selectedCommitSha == "deadbeef1234567" &&
                        it.commitsSheet.commitDetail != null
                }

                assertEquals(RepoActiveSubpage.COMMITS, harness.viewModel.uiState.value.activeSubpage)
                assertEquals(RepoActiveSubpage.CODE, harness.viewModel.uiState.value.commitsSheet.returnSubpage)
                assertEquals("deadbeef1234567", harness.viewModel.uiState.value.commitsSheet.selectedCommitSha)

                harness.viewModel.closeCommitDetail()
                harness.awaitState {
                    it.activeSubpage == RepoActiveSubpage.CODE &&
                        it.commitsSheet.selectedCommitSha == null
                }

                assertEquals(RepoActiveSubpage.CODE, harness.viewModel.uiState.value.activeSubpage)
                assertEquals(
                    "feature/repo/RepoCodeScreen.kt",
                    harness.viewModel.uiState.value.codeBrowser.selectedFile
                        ?.path,
                )
                assertNull(harness.viewModel.uiState.value.commitsSheet.returnSubpage)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `canManageActions reflects viewerCanPush for read-only and writable repositories`() =
        runBlocking {
            val readOnly = TestHarness(viewerCanPush = false)
            try {
                readOnly.viewModel.loadRepo("xihale", "lithub")
                readOnly.awaitState { it.repo != null }
                assertFalse(readOnly.viewModel.uiState.value.canManageActions)
            } finally {
                readOnly.close()
            }

            val writable = TestHarness(viewerCanPush = true)
            try {
                writable.viewModel.loadRepo("xihale", "lithub")
                writable.awaitState { it.repo != null }
                assertTrue(writable.viewModel.uiState.value.canManageActions)
            } finally {
                writable.close()
            }
        }

    @Test
    fun `code viewer deep link on slash-named branch resolves longest branch prefix and opens file`() =
        runBlocking {
            val harness =
                TestHarness(
                    fileHandler = { path, ref ->
                        if (ref == "feature/nav" && path == "src/App.kt") {
                            Result.success(
                                CodeFile(
                                    repoFullName = "xihale/lithub",
                                    path = path,
                                    branch = ref,
                                    language = "Kotlin",
                                    lines = listOf("fun app() {}"),
                                ),
                            )
                        } else {
                            Result.failure(IllegalStateException("HTTP 404 Not Found"))
                        }
                    },
                    branchesHandler = {
                        Result.success(
                            listOf(
                                RepoBranchItem(name = "main", sha = "1111111"),
                                RepoBranchItem(name = "feature", sha = "2222222"),
                                RepoBranchItem(name = "feature/nav", sha = "3333333"),
                            ),
                        )
                    },
                )
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination =
                        RepoInitialDestination.CodeViewer(
                            ref = "feature",
                            path = "nav/src/App.kt",
                            startLine = 10,
                            endLine = 20,
                            refAndPath = "feature/nav/src/App.kt",
                        ),
                )
                harness.awaitState {
                    it.activeBranch == "feature/nav" &&
                        it.codeBrowser.selectedFile?.path == "src/App.kt"
                }

                assertEquals("feature/nav", harness.viewModel.uiState.value.activeBranch)
                assertEquals(
                    "src/App.kt",
                    harness.viewModel.uiState.value.codeBrowser.selectedFile
                        ?.path,
                )
                assertEquals("src", harness.viewModel.uiState.value.codeBrowser.currentPath)
                assertEquals(10, harness.viewModel.uiState.value.codeBrowser.targetStartLine)
                assertEquals(20, harness.viewModel.uiState.value.codeBrowser.targetEndLine)
                assertNull(harness.viewModel.uiState.value.codeBrowser.fallbackExternalUrl)
                assertEquals(1, harness.branchesCallCount)
                assertEquals(1, harness.tagsCallCount)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `code browser deep link on slash-named tag resolves ref and remaining directory`() =
        runBlocking {
            val harness =
                TestHarness(
                    directoryHandler = { path, ref ->
                        if (ref == "release/v1.0" && path == "docs/guides") {
                            Result.success(
                                listOf(
                                    RepoContentItem(name = "setup.md", path = "docs/guides/setup.md", type = "file"),
                                ),
                            )
                        } else {
                            Result.failure(IllegalStateException("HTTP 404 Not Found"))
                        }
                    },
                    tagsHandler = {
                        Result.success(listOf(RepoBranchItem(name = "release/v1.0", sha = "4444444")))
                    },
                )
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination =
                        RepoInitialDestination.CodeBrowser(
                            ref = "release",
                            path = "v1.0/docs/guides",
                            refAndPath = "release/v1.0/docs/guides",
                        ),
                )
                harness.awaitState {
                    it.activeBranch == "release/v1.0" &&
                        it.codeBrowser.currentPath == "docs/guides" &&
                        it.codeBrowser.entries.isNotEmpty()
                }

                assertEquals("release/v1.0", harness.viewModel.uiState.value.activeBranch)
                assertEquals("docs/guides", harness.viewModel.uiState.value.codeBrowser.currentPath)
                assertEquals("docs/guides", harness.viewModel.uiState.value.codeBrowser.resolvedInitialPath)
                assertEquals(
                    "setup.md",
                    harness.viewModel.uiState.value.codeBrowser.entries
                        .first()
                        .name,
                )
                assertNull(harness.viewModel.uiState.value.codeBrowser.fallbackExternalUrl)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `single-segment deep link succeeds without calling getRepoBranches or getRepoTags`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination =
                        RepoInitialDestination.CodeViewer(
                            ref = "main",
                            path = "README.md",
                            refAndPath = "main/README.md",
                        ),
                )
                harness.awaitState { it.codeBrowser.selectedFile?.path == "README.md" }

                assertEquals(0, harness.branchesCallCount)
                assertEquals(0, harness.tagsCallCount)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `initialDestination Commits with branch loads commits for that multi-segment branch`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Commits(branch = "feature/auth-v2"),
                )
                harness.awaitState {
                    it.activeSubpage == RepoActiveSubpage.COMMITS &&
                        it.activeBranch == "feature/auth-v2" &&
                        it.commitsSheet.loadedBranch == "feature/auth-v2"
                }

                assertEquals("feature/auth-v2", harness.viewModel.uiState.value.activeBranch)
                assertEquals("feature/auth-v2", harness.viewModel.uiState.value.commitsSheet.loadedBranch)
                assertNull(harness.viewModel.uiState.value.commitsSheet.pathFilter)
                assertEquals(listOf("feature/auth-v2"), harness.commitsCalls)
                assertTrue(harness.fileCommitsCalls.isEmpty())
            } finally {
                harness.close()
            }
        }

    private fun sampleCommit(
        sha: String,
        message: String,
    ) = CommitSummary(
        sha = sha,
        shortSha = sha.take(7),
        messageHeadline = message,
        authorName = "Alice",
        authorLogin = "alice",
        authoredAt = "2026-01-01T00:00:00Z",
    )

    @Test
    fun `initialDestination Commits resolves main ref and README path on 404`() =
        runBlocking {
            val harness =
                TestHarness(
                    commitsHandler = { branch ->
                        if (branch == "main/README.md") {
                            Result.failure(IllegalStateException("HTTP 404 Not Found"))
                        } else {
                            Result.success(PagedResult(listOf(sampleCommit("branch1", "All")), 1, false))
                        }
                    },
                    branchesHandler = { Result.success(listOf(RepoBranchItem(name = "main", sha = "1111111"))) },
                )
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Commits(refAndPath = "main/README.md"),
                )
                harness.awaitState {
                    it.repo != null &&
                        it.commitsSheet.loadedBranch == "main" &&
                        it.commitsSheet.pathFilter == "README.md" &&
                        it.commitsSheet.commits.isNotEmpty()
                }
                assertEquals("main", harness.viewModel.uiState.value.activeBranch)
                assertNull(harness.viewModel.uiState.value.commitsSheet.fallbackExternalUrl)
                assertEquals(listOf(Triple("README.md", "main", 1)), harness.fileCommitsCalls)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `path-scoped commits resolve slashed branch, paginate, and clear filter`() =
        runBlocking {
            val branches =
                listOf("main", "feature", "feature/auth").mapIndexed { index, name ->
                    RepoBranchItem(name = name, sha = "${index + 1}".repeat(7))
                }
            val harness =
                TestHarness(
                    commitsHandler = { branch ->
                        if (branch == "feature/auth/src/App.kt") {
                            Result.failure(IllegalStateException("HTTP 404 Not Found"))
                        } else {
                            Result.success(PagedResult(listOf(sampleCommit("fullbranch001", "All")), 1, false))
                        }
                    },
                    branchesHandler = { Result.success(branches) },
                ).apply {
                    fileCommitsHandler = { path, ref, page ->
                        val commit = sampleCommit("sha_p$page", "$path@$ref#$page")
                        Result.success(PagedResult(listOf(commit), page, page == 1))
                    }
                }
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Commits(refAndPath = "feature/auth/src/App.kt"),
                )
                harness.awaitState {
                    it.repo != null &&
                        it.activeBranch == "feature/auth" &&
                        it.commitsSheet.loadedBranch == "feature/auth" &&
                        it.commitsSheet.pathFilter == "src/App.kt" &&
                        it.commitsSheet.hasMore
                }
                harness.viewModel.loadMoreCommits()
                harness.awaitState { it.commitsSheet.commits.size == 2 && !it.commitsSheet.isLoadingMore }
                assertEquals(
                    listOf(Triple("src/App.kt", "feature/auth", 1), Triple("src/App.kt", "feature/auth", 2)),
                    harness.fileCommitsCalls,
                )
                harness.viewModel.clearCommitsPathFilter()
                harness.awaitState {
                    it.activeBranch == "feature/auth" &&
                        it.commitsSheet.pathFilter == null &&
                        it.commitsSheet.commits
                            .firstOrNull()
                            ?.sha == "fullbranch001"
                }
                assertEquals("feature/auth", harness.viewModel.uiState.value.activeBranch)
                assertEquals("feature/auth", harness.viewModel.uiState.value.commitsSheet.loadedBranch)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `commits deep link retries commit SHA prefix with path and falls back on unresolvable ref`() =
        runBlocking {
            val shaHarness =
                TestHarness(
                    commitsHandler = { Result.failure(IllegalStateException("HTTP 404 Not Found")) },
                    branchesHandler = { Result.success(listOf(RepoBranchItem(name = "main", sha = "1111111"))) },
                )
            try {
                shaHarness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Commits(refAndPath = "deadbeef/src/App.kt"),
                )
                shaHarness.awaitState {
                    it.repo != null &&
                        it.commitsSheet.loadedBranch == "deadbeef" &&
                        it.commitsSheet.pathFilter == "src/App.kt"
                }
                assertEquals("main", shaHarness.viewModel.uiState.value.activeBranch)
                assertEquals(listOf(Triple("src/App.kt", "deadbeef", 1)), shaHarness.fileCommitsCalls)
            } finally {
                shaHarness.close()
            }

            val fallbackHarness =
                TestHarness(
                    commitsHandler = { Result.failure(IllegalStateException("HTTP 404 Not Found")) },
                    branchesHandler = { Result.success(listOf(RepoBranchItem(name = "main", sha = "1111111"))) },
                )
            try {
                fallbackHarness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Commits(refAndPath = "deleted/design spec #2.md"),
                )
                fallbackHarness.awaitState {
                    it.repo != null && it.commitsSheet.fallbackExternalUrl != null
                }
                assertEquals("main", fallbackHarness.viewModel.uiState.value.activeBranch)
                assertEquals(
                    "https://github.com/xihale/lithub/commits/deleted/design%20spec%20%232.md",
                    fallbackHarness.viewModel.uiState.value.commitsSheet.fallbackExternalUrl,
                )
                fallbackHarness.viewModel.consumeCommitsFallbackUrl()
                fallbackHarness.awaitState { it.commitsSheet.fallbackExternalUrl == null }
            } finally {
                fallbackHarness.close()
            }
        }

    @Test
    fun `unmatched multi-segment ref emits percent-encoded external fallback url`() =
        runBlocking {
            val harness =
                TestHarness(
                    fileHandler = { _, _ -> Result.failure(IllegalStateException("HTTP 404 Not Found")) },
                    branchesHandler = { Result.success(listOf(RepoBranchItem(name = "main", sha = "1111111"))) },
                    tagsHandler = { Result.success(emptyList()) },
                )
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination =
                        RepoInitialDestination.CodeViewer(
                            ref = "unknown",
                            path = "branch/design spec #2.md",
                            startLine = 5,
                            endLine = 12,
                            refAndPath = "unknown/branch/design spec #2.md",
                        ),
                )
                harness.awaitState { it.codeBrowser.fallbackExternalUrl != null }

                assertEquals(
                    "https://github.com/xihale/lithub/blob/unknown/branch/design%20spec%20%232.md#L5-L12",
                    harness.viewModel.uiState.value.codeBrowser.fallbackExternalUrl,
                )
                harness.viewModel.consumeCodeBrowserFallbackUrl()
                harness.awaitState { it.codeBrowser.fallbackExternalUrl == null }
                assertNull(harness.viewModel.uiState.value.codeBrowser.fallbackExternalUrl)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `initialDestination Releases with selectLatest selects latest published release`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Releases(selectLatest = true),
                )
                harness.awaitState {
                    it.activeSubpage == RepoActiveSubpage.RELEASES &&
                        it.releasesSheet.selectedRelease != null
                }

                assertEquals(
                    "2",
                    harness.viewModel.uiState.value.releasesSheet.selectedRelease
                        ?.id,
                )
                assertEquals(
                    "v1.5.0",
                    harness.viewModel.uiState.value.releasesSheet.selectedRelease
                        ?.tagName,
                )
                assertEquals("2", harness.viewModel.uiState.value.releasesSheet.autoSelectedLatestReleaseId)
                assertFalse(harness.viewModel.uiState.value.releasesSheet.selectLatestPending)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `initialDestination Security, Settings, Forks, and People open matching subpages`() =
        runBlocking {
            val cases =
                listOf(
                    RepoInitialDestination.Security() to RepoActiveSubpage.SECURITY,
                    RepoInitialDestination.Settings to RepoActiveSubpage.SETTINGS,
                    RepoInitialDestination.Forks to RepoActiveSubpage.FORKS,
                    RepoInitialDestination.People(initialTab = 1) to RepoActiveSubpage.PEOPLE,
                )
            for ((destination, expectedSubpage) in cases) {
                val harness = TestHarness()
                try {
                    harness.viewModel.loadRepo(
                        owner = "xihale",
                        name = "lithub",
                        initialDestination = destination,
                    )
                    harness.awaitState { it.activeSubpage == expectedSubpage }
                    assertEquals(expectedSubpage, harness.viewModel.uiState.value.activeSubpage)
                    if (destination is RepoInitialDestination.People) {
                        assertEquals(1, harness.viewModel.uiState.value.peopleSheet.selectedTab)
                    }
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun `selectBranch and refresh on non-default branch use single getRepoReadme and skip overview README`() =
        runBlocking {
            val harness =
                TestHarness().apply {
                    readmeHandler = { ref -> Result.success("# Lowercase README on $ref") }
                }
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null && it.effectiveReadme == "# LitHub" }
                harness.overviewIncludeReadmeCalls.clear()
                harness.readmeCalls.clear()
                harness.fileCalls.clear()

                harness.viewModel.selectBranch("release/2.0")
                harness.awaitState {
                    it.activeBranch == "release/2.0" &&
                        !it.isLoadingReadme &&
                        it.effectiveReadme == "# Lowercase README on release/2.0"
                }

                assertEquals(listOf("release/2.0"), harness.readmeCalls)
                assertTrue("Expected zero getRepoFileContent calls", harness.fileCalls.isEmpty())

                harness.overviewIncludeReadmeCalls.clear()
                harness.readmeCalls.clear()
                harness.fileCalls.clear()
                harness.readmeHandler = { ref -> Result.success("# Refreshed README on $ref") }

                harness.viewModel.refresh()
                harness.awaitState {
                    !it.isRefreshing &&
                        !it.isLoadingReadme &&
                        it.effectiveReadme == "# Refreshed README on release/2.0"
                }

                assertEquals(listOf(false), harness.overviewIncludeReadmeCalls)
                assertEquals(listOf("release/2.0"), harness.readmeCalls)
                assertTrue("Expected zero getRepoFileContent calls on refresh", harness.fileCalls.isEmpty())
            } finally {
                harness.close()
            }
        }

    @Test
    fun `refresh preserves cleared readmeError when parallel branch README fetch succeeds`() =
        runBlocking {
            val harness = TestHarness()
            harness.overviewHandler = { includeReadme ->
                assertFalse("Expected includeReadme=false on non-default branch refresh", includeReadme)
                harness.sampleRepo.copy(readmeError = GitHubError.NetworkError)
            }
            harness.readmeHandler = { ref -> Result.success("# Fresh branch README on $ref") }
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.selectBranch("develop")
                harness.awaitState { it.activeBranch == "develop" && !it.isLoadingReadme }

                harness.viewModel.refresh()
                harness.awaitState { !it.isRefreshing && !it.isLoadingReadme }

                assertNull(
                    harness.viewModel.uiState.value.repo
                        ?.readmeError,
                )
                assertEquals("# Fresh branch README on develop", harness.viewModel.uiState.value.effectiveReadme)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `refresh falls back to branch README when server changes default branch during refresh`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null && it.effectiveReadme == "# LitHub" }

                // User explicitly selects "main" (which currently matches defaultBranch)
                harness.viewModel.selectBranch("main")
                harness.awaitState { it.activeBranch == "main" }

                harness.overviewIncludeReadmeCalls.clear()
                harness.readmeCalls.clear()
                harness.overviewHandler = { _ ->
                    harness.sampleRepo.copy(defaultBranch = "trunk", readmePreview = "# Trunk README")
                }
                harness.readmeHandler = { ref -> Result.success("# Main branch README on $ref") }

                harness.viewModel.refresh()
                harness.awaitState {
                    !it.isRefreshing &&
                        !it.isLoadingReadme &&
                        it.effectiveReadme == "# Main branch README on main"
                }

                assertEquals(listOf(true), harness.overviewIncludeReadmeCalls)
                assertEquals(listOf("main"), harness.readmeCalls)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `non-default branch switch and refresh complete in a single parallel round-trip delay`() =
        runBlocking {
            val requestDelayMs = 100L
            val harness =
                TestHarness().apply {
                    overviewHandler = { _ ->
                        delay(requestDelayMs)
                        null
                    }
                    readmeHandler = { ref ->
                        delay(requestDelayMs)
                        Result.success("# Delayed README on $ref")
                    }
                }
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null && !it.isLoading }

                val switchElapsedMs =
                    measureTimeMillis {
                        harness.viewModel.selectBranch("feature/rst-readme")
                        harness.awaitState {
                            it.activeBranch == "feature/rst-readme" &&
                                !it.isLoadingReadme &&
                                it.effectiveReadme == "# Delayed README on feature/rst-readme"
                        }
                    }
                assertEquals(listOf("feature/rst-readme"), harness.readmeCalls)
                assertTrue("Expected zero getRepoFileContent calls", harness.fileCalls.isEmpty())
                assertTrue(
                    "Expected single-request branch switch (< 180ms), took ${switchElapsedMs}ms",
                    switchElapsedMs < 180L,
                )

                harness.overviewIncludeReadmeCalls.clear()
                harness.readmeCalls.clear()
                harness.readmeHandler = { ref ->
                    delay(requestDelayMs)
                    Result.success("# Parallel refreshed README on $ref")
                }

                val refreshElapsedMs =
                    measureTimeMillis {
                        harness.viewModel.refresh()
                        harness.awaitState {
                            !it.isRefreshing &&
                                !it.isLoadingReadme &&
                                it.effectiveReadme == "# Parallel refreshed README on feature/rst-readme"
                        }
                    }
                assertEquals(listOf(false), harness.overviewIncludeReadmeCalls)
                assertEquals(listOf("feature/rst-readme"), harness.readmeCalls)
                assertTrue(
                    "Expected parallel overview + branch README refresh (< 180ms), took ${refreshElapsedMs}ms",
                    refreshElapsedMs < 180L,
                )
            } finally {
                harness.close()
            }
        }
}
