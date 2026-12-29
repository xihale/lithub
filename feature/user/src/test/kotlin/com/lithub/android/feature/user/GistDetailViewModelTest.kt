package com.lithub.android.feature.user

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistFileItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubUser
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GistDetailViewModelTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun load_fetchesGistAndComments_andDeterminesOwnershipForOwnerlessUrl() {
        val loadedGist =
            GistSummary(
                id = "6cad326836d38bd3a7ae",
                ownerLogin = "OctoCat",
                description = "Hello Gist",
                isPublic = true,
                commentsCount = 1,
                files =
                    listOf(
                        GistFileItem(
                            filename = "hello.kt",
                            language = "Kotlin",
                            size = 22L,
                            content = "fun main() = println()",
                        ),
                    ),
                htmlUrl = "https://gist.github.com/OctoCat/6cad326836d38bd3a7ae",
            )
        val comments =
            listOf(
                GistCommentItem(
                    id = 1L,
                    authorLogin = "alice",
                    body = "Nice snippet",
                    createdAt = "2026-01-01T00:00:00Z",
                ),
            )
        val repo =
            FakeGistDetailRepository(
                gistDetailResult = Result.success(loadedGist),
                commentsResult = Result.success(comments),
            )
        val authRepo = fakeAuthRepository(signedInLogin = "octocat")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = GistDetailViewModel(repo, authRepo, scope)
            vm.load(gistId = "6cad326836d38bd3a7ae", owner = null)

            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertNull(state.errorMessage)
            assertEquals("Hello Gist", state.gist.description)
            assertEquals("OctoCat", state.gist.ownerLogin)
            assertTrue(state.isOwner)
            assertEquals(1, state.comments.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun postComment_updateGist_andDeleteGist_workForOwner() {
        val loadedGist =
            GistSummary(
                id = "6cad326836d38bd3a7ae",
                ownerLogin = "octocat",
                description = "Initial",
                isPublic = true,
                commentsCount = 0,
                files =
                    listOf(
                        GistFileItem(
                            filename = "main.kt",
                            language = "Kotlin",
                            size = 16L,
                            content = "val a = 1",
                        ),
                    ),
                htmlUrl = "https://gist.github.com/octocat/6cad326836d38bd3a7ae",
            )
        val updatedGist = loadedGist.copy(description = "Updated")
        val createdComment =
            GistCommentItem(
                id = 42L,
                authorLogin = "octocat",
                body = "LGTM",
                createdAt = "2026-01-02T00:00:00Z",
            )
        val repo =
            FakeGistDetailRepository(
                gistDetailResult = Result.success(loadedGist),
                commentsResult = Result.success(emptyList()),
                addCommentResult = Result.success(createdComment),
                updateGistResult = Result.success(updatedGist),
                deleteGistResult = Result.success(Unit),
            )
        val authRepo = fakeAuthRepository(signedInLogin = "octocat")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = GistDetailViewModel(repo, authRepo, scope)
            vm.load(gistId = loadedGist.id)

            var postedCallbackCount = 0
            vm.postComment("LGTM") { postedCallbackCount++ }
            assertEquals(1, postedCallbackCount)
            assertEquals(1, vm.uiState.value.comments.size)
            assertEquals(1, vm.uiState.value.gist.commentsCount)

            vm.openEditGistDialog()
            assertNotNull(vm.uiState.value.editingGist)
            vm.updateGist(
                description = "Updated",
                originalFilename = "main.kt",
                filename = "main.kt",
                content = "val a = 2",
            )
            assertNull(vm.uiState.value.editingGist)
            assertEquals("Updated", vm.uiState.value.gist.description)

            vm.requestDeleteGist()
            assertNotNull(vm.uiState.value.deletingGist)
            vm.confirmDeleteGist()
            assertTrue(vm.uiState.value.isDeleted)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun nonOwnerCannotEditOrDelete_andRetryRecoversFromError() {
        val loadedGist =
            GistSummary(
                id = "6cad326836d38bd3a7ae",
                ownerLogin = "someone-else",
                description = "Other user gist",
                files = listOf(GistFileItem(filename = "a.txt", content = "hello")),
                htmlUrl = "https://gist.github.com/someone-else/6cad326836d38bd3a7ae",
            )
        val repo =
            FakeGistDetailRepository(
                gistDetailResult = Result.failure(IOException("offline")),
                commentsResult = Result.success(emptyList()),
            )
        val authRepo = fakeAuthRepository(signedInLogin = "octocat")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = GistDetailViewModel(repo, authRepo, scope)
            vm.load(gistId = loadedGist.id)
            assertNotNull(vm.uiState.value.errorMessage)

            repo.gistDetailResult = Result.success(loadedGist)
            vm.retry()
            assertNull(vm.uiState.value.errorMessage)
            assertFalse(vm.uiState.value.isOwner)

            vm.openEditGistDialog()
            assertNull(vm.uiState.value.editingGist)
            vm.requestDeleteGist()
            assertNull(vm.uiState.value.deletingGist)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun postComment_failureSkipsOnSuccessAndSetsError_retrySuccessInvokesOnSuccessAndAppendsComment() {
        val loadedGist =
            GistSummary(
                id = "gist-42",
                ownerLogin = "octocat",
                description = "Snippet",
                isPublic = true,
                commentsCount = 0,
            )
        val createdComment = GistCommentItem(id = 1L, authorLogin = "octocat", body = "Great snippet!")
        val repo =
            FakeGistDetailRepository(
                gistDetailResult = Result.success(loadedGist),
                commentsResult = Result.success(emptyList()),
                addCommentResult = Result.failure(IOException("Offline")),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = GistDetailViewModel(repo, fakeAuthRepository(signedInLogin = "octocat"), scope)
            vm.load(gistId = loadedGist.id)

            var onSuccessCount = 0
            vm.postComment("Great snippet!") { onSuccessCount++ }

            assertEquals(0, onSuccessCount)
            assertFalse(vm.uiState.value.isPostingComment)
            assertNotNull(vm.uiState.value.snackbarError)
            assertNull(vm.uiState.value.snackbarMessage)
            assertTrue(
                vm.uiState.value.comments
                    .isEmpty(),
            )
            assertEquals(0, vm.uiState.value.gist.commentsCount)

            repo.addCommentResult = Result.success(createdComment)
            vm.postComment("Great snippet!") { onSuccessCount++ }

            assertEquals(1, onSuccessCount)
            assertFalse(vm.uiState.value.isPostingComment)
            assertEquals(listOf(createdComment), vm.uiState.value.comments)
            assertEquals(1, vm.uiState.value.gist.commentsCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun refresh_failurePreservesLoadedFilesAndComments() {
        val loadedGist =
            GistSummary(
                id = "gist-42",
                ownerLogin = "octocat",
                description = "Loaded gist",
                isPublic = true,
                files = listOf(GistFileItem(filename = "main.kt", language = "Kotlin", content = "println(\"hello\")")),
            )
        val loadedComments =
            listOf(
                GistCommentItem(
                    id = 1L,
                    authorLogin = "alice",
                    body = "Existing comment",
                    createdAt = "2026-01-01T00:00:00Z",
                ),
            )
        val repo =
            FakeGistDetailRepository(
                gistDetailResult = Result.success(loadedGist),
                commentsResult = Result.success(loadedComments),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = GistDetailViewModel(repo, fakeAuthRepository(signedInLogin = "octocat"), scope)
            vm.load(gistId = loadedGist.id)
            assertEquals(
                "println(\"hello\")",
                vm.uiState.value.gist.files
                    .first()
                    .content,
            )
            assertEquals(1, vm.uiState.value.comments.size)

            repo.gistDetailResult = Result.failure(IOException("offline"))
            repo.commentsResult = Result.failure(IOException("offline"))
            vm.refresh()

            val afterFailure = vm.uiState.value
            assertFalse(afterFailure.isRefreshing)
            assertNotNull(afterFailure.errorMessage)
            assertNotNull(afterFailure.commentsError)
            assertEquals(
                "println(\"hello\")",
                afterFailure.gist.files
                    .first()
                    .content,
            )
            assertEquals(1, afterFailure.comments.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun gistDetailScreen_openInBrowser_usesLocalExternalUrlOpenerInsteadOfOnOpenUrl() {
        val externalUrls = mutableListOf<String>()
        val inAppUrls = mutableListOf<String>()
        val gist =
            GistSummary(
                id = "6cad326836d38bd3a7ae",
                ownerLogin = "octocat",
                description = "External link test",
                files =
                    listOf(
                        GistFileItem(
                            filename = "hello.kt",
                            language = "Kotlin",
                            size = 16L,
                            content = "val x = 1",
                        ),
                    ),
                htmlUrl = "https://gist.github.com/octocat/6cad326836d38bd3a7ae",
            )

        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalExternalUrlOpener provides { externalUrls += it }) {
                    GistDetailScreen(
                        gist = gist,
                        isLoading = false,
                        errorMessage = null,
                        onRetry = {},
                        onOpenUrl = { inAppUrls += it },
                        onBack = {},
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("More actions").performClick()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(listOf("https://gist.github.com/octocat/6cad326836d38bd3a7ae"), externalUrls)
        assertTrue(inAppUrls.isEmpty())
    }

    @Test
    fun updateGist_andConfirmDeleteGist_incrementMutationVersion() {
        val loadedGist =
            GistSummary(
                id = "gist-mutation-1",
                ownerLogin = "octocat",
                description = "Initial",
                isPublic = true,
                files = listOf(GistFileItem(filename = "main.kt", content = "val a = 1")),
            )
        val updatedGist = loadedGist.copy(description = "Updated")
        val repo =
            FakeGistDetailRepository(
                gistDetailResult = Result.success(loadedGist),
                commentsResult = Result.success(emptyList()),
                updateGistResult = Result.success(updatedGist),
                deleteGistResult = Result.success(Unit),
            )
        val authRepo = fakeAuthRepository(signedInLogin = "octocat")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = GistDetailViewModel(repo, authRepo, scope)
            vm.load(gistId = loadedGist.id)
            assertEquals(0, vm.uiState.value.mutationVersion)

            vm.updateGist(
                description = "Updated",
                originalFilename = "main.kt",
                filename = "main.kt",
                content = "val a = 2",
            )
            assertEquals(1, vm.uiState.value.mutationVersion)

            vm.requestDeleteGist()
            vm.confirmDeleteGist()
            assertEquals(2, vm.uiState.value.mutationVersion)
            assertTrue(vm.uiState.value.isDeleted)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun gistDetailScreen_tappingOwnerAndCommentAuthor_invokesOnUserClickWith48dpTouchTargets() {
        val clickedUsers = mutableListOf<String>()
        val gist =
            GistSummary(
                id = "gist-owner-click",
                ownerLogin = "octocat",
                description = "Clickable owner test",
                isPublic = true,
                files = listOf(GistFileItem(filename = "hello.kt", content = "val x = 1")),
            )
        val comments =
            persistentListOf(
                GistCommentItem(
                    id = 10L,
                    authorLogin = "alice",
                    body = "Nice snippet",
                    createdAt = "2026-01-01T00:00:00Z",
                ),
            )

        composeRule.setContent {
            LitHubTheme {
                GistDetailScreen(
                    gist = gist,
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onOpenUrl = {},
                    onBack = {},
                    onUserClick = { clickedUsers += it },
                    comments = comments,
                )
            }
        }

        val ownerNode = composeRule.onNodeWithText("@octocat").assertIsDisplayed()
        val commentAuthorNode = composeRule.onNodeWithText("alice").assertIsDisplayed()

        with(composeRule.density) {
            val ownerHeight =
                ownerNode
                    .fetchSemanticsNode()
                    .touchBoundsInRoot.height
                    .toDp()
            val authorHeight =
                commentAuthorNode
                    .fetchSemanticsNode()
                    .touchBoundsInRoot.height
                    .toDp()
            assertTrue(
                "Owner row touch height ($ownerHeight) must be >= 48dp",
                ownerHeight >= 48.dp,
            )
            assertTrue(
                "Comment author touch height ($authorHeight) must be >= 48dp",
                authorHeight >= 48.dp,
            )
        }

        ownerNode.performClick()
        commentAuthorNode.performClick()

        assertEquals(listOf("octocat", "alice"), clickedUsers)
    }

    @Test
    fun gistDetailScreen_hostInvokesOnGistMutatedOnEditAndBeforeOnBackOnDelete() {
        val loadedGist =
            GistSummary(
                id = "gist-host-mutation",
                ownerLogin = "octocat",
                description = "Original",
                isPublic = true,
                files = listOf(GistFileItem(filename = "main.kt", content = "val x = 1")),
            )
        val updatedGist = loadedGist.copy(description = "Edited")
        val repo =
            FakeGistDetailRepository(
                gistDetailResult = Result.success(loadedGist),
                commentsResult = Result.success(emptyList()),
                updateGistResult = Result.success(updatedGist),
                deleteGistResult = Result.success(Unit),
            )
        val authRepo = fakeAuthRepository(signedInLogin = "octocat")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val events = mutableListOf<String>()
        try {
            val vm = GistDetailViewModel(repo, authRepo, scope)
            composeRule.setContent {
                LitHubTheme {
                    GistDetailScreen(
                        gistId = loadedGist.id,
                        owner = loadedGist.ownerLogin,
                        onBack = { events += "back" },
                        onOpenUrl = {},
                        onUserClick = {},
                        onGistMutated = { events += "mutated" },
                        viewModel = vm,
                    )
                }
            }
            composeRule.waitForIdle()
            assertTrue(events.isEmpty())

            vm.updateGist(
                description = "Edited",
                originalFilename = "main.kt",
                filename = "main.kt",
                content = "val x = 2",
            )
            composeRule.waitForIdle()
            assertEquals(listOf("mutated"), events)

            vm.requestDeleteGist()
            vm.confirmDeleteGist()
            composeRule.waitForIdle()
            assertEquals(listOf("mutated", "mutated", "back"), events)
        } finally {
            scope.cancel()
        }
    }
}

private fun fakeAuthRepository(signedInLogin: String?): AuthRepository {
    val authStateFlow: StateFlow<AuthState> =
        MutableStateFlow(
            if (signedInLogin != null) {
                AuthState.SignedIn(
                    user =
                        GitHubUser(
                            login = signedInLogin,
                            name = signedInLogin,
                            avatarUrl = "",
                            bio = "",
                            publicRepos = 0,
                            followers = 0,
                        ),
                )
            } else {
                AuthState.SignedOut
            },
        )
    return Proxy.newProxyInstance(
        AuthRepository::class.java.classLoader,
        arrayOf(AuthRepository::class.java),
    ) { _, method, _ ->
        when (method.name) {
            "getAuthState" -> authStateFlow
            else -> throw UnsupportedOperationException("Unexpected AuthRepository call: ${method.name}")
        }
    } as AuthRepository
}

private class FakeGistDetailRepository(
    var gistDetailResult: Result<GistSummary>,
    var commentsResult: Result<List<GistCommentItem>>,
    var addCommentResult: Result<GistCommentItem> = Result.failure(IOException("Not configured")),
    var updateGistResult: Result<GistSummary> = Result.failure(IOException("Not configured")),
    var deleteGistResult: Result<Unit> = Result.failure(IOException("Not configured")),
    private val delegate: LitHubRepository =
        Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            throw UnsupportedOperationException("Unexpected LitHubRepository call: ${method.name}")
        } as LitHubRepository,
) : LitHubRepository by delegate {
    override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

    override suspend fun getGistDetail(gistId: String): Result<GistSummary> = gistDetailResult

    override suspend fun getGistComments(
        gistId: String,
        page: Int,
        perPage: Int,
    ): Result<com.lithub.android.core.model.PagedResult<GistCommentItem>> =
        commentsResult.map {
            com.lithub.android.core.model
                .PagedResult(items = it, page = page, hasNextPage = false)
        }

    override suspend fun addGistComment(
        gistId: String,
        body: String,
    ): Result<GistCommentItem> = addCommentResult

    override suspend fun updateGist(
        gistId: String,
        description: String,
        files: Map<String, String?>,
    ): Result<GistSummary> = updateGistResult

    override suspend fun deleteGist(gistId: String): Result<Unit> = deleteGistResult
}
