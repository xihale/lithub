package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class IssueDetailDraftStateFlowTest {
    private class FakeIssueRepository(
        private val issueDetail: IssueDetail,
        var postCommentResult: Result<TimelineComment> =
            Result.success(
                TimelineComment(
                    id = "c-new",
                    databaseId = 999L,
                    authorLogin = "alice",
                    body = "posted",
                    createdAtRelative = "just now",
                ),
            ),
        var postCommentDeferred: CompletableDeferred<Result<TimelineComment>>? = null,
        var updateIssueDeferred: CompletableDeferred<Result<IssueDetail>>? = null,
        var updateCommentDeferred: CompletableDeferred<Result<TimelineComment>>? = null,
    ) : LitHubRepository by unimplementedIssueRepo() {
        override fun observePendingActions(): Flow<List<OfflinePendingAction>> = flowOf(emptyList())

        override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override suspend fun getIssueDetail(
            owner: String,
            repo: String,
            number: Int,
        ): Result<IssueDetail> = Result.success(issueDetail.copy(owner = owner, repo = repo, number = number))

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> =
            Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false, lastPage = 1))

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(emptyList())

        override suspend fun postIssueComment(
            owner: String,
            repo: String,
            number: Int,
            body: String,
        ): Result<TimelineComment> = postCommentDeferred?.await() ?: postCommentResult

        override suspend fun updateIssue(
            owner: String,
            repo: String,
            number: Int,
            title: String?,
            body: String?,
            state: String?,
            stateReason: String?,
            assignees: List<String>?,
            milestone: Int?,
        ): Result<IssueDetail> =
            updateIssueDeferred?.await()
                ?: Result.success(
                    issueDetail.copy(
                        owner = owner,
                        repo = repo,
                        number = number,
                        title = title ?: issueDetail.title,
                        body = body ?: issueDetail.body,
                    ),
                )

        override suspend fun updateIssueComment(
            owner: String,
            repo: String,
            commentId: Long,
            body: String,
        ): Result<TimelineComment> =
            updateCommentDeferred?.await()
                ?: Result.success(
                    TimelineComment(
                        id = commentId.toString(),
                        databaseId = commentId,
                        authorLogin = "alice",
                        body = body,
                        createdAtRelative = "just now",
                    ),
                )
    }

    private class FakeAuthRepository(
        login: String = "alice",
    ) : AuthRepository by unimplementedIssueAuth() {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = "")),
            )
    }

    private class TestHarness(
        val repo: FakeIssueRepository,
        val vm: IssueDetailViewModel,
        val scope: CoroutineScope,
    ) {
        val uiStateEmissions = mutableListOf<IssueDetailUiState>()
        val commentEmissions = mutableListOf<String>()
        val hasCommentDraftEmissions = mutableListOf<Boolean>()
        val editTitleEmissions = mutableListOf<String>()
        val editBodyEmissions = mutableListOf<String>()
        val hasUnsavedIssueEditEmissions = mutableListOf<Boolean>()
        val editCommentEmissions = mutableListOf<String>()
        val hasUnsavedCommentEditEmissions = mutableListOf<Boolean>()

        private val jobs: List<Job> =
            listOf(
                scope.launch { vm.uiState.collect { uiStateEmissions += it } },
                scope.launch { vm.commentDraft.collect { commentEmissions += it } },
                scope.launch { vm.hasCommentDraft.collect { hasCommentDraftEmissions += it } },
                scope.launch { vm.editTitleDraft.collect { editTitleEmissions += it } },
                scope.launch { vm.editBodyDraft.collect { editBodyEmissions += it } },
                scope.launch { vm.hasUnsavedIssueEdit.collect { hasUnsavedIssueEditEmissions += it } },
                scope.launch { vm.editCommentDraft.collect { editCommentEmissions += it } },
                scope.launch { vm.hasUnsavedCommentEdit.collect { hasUnsavedCommentEditEmissions += it } },
            )

        fun close() {
            jobs.forEach { it.cancel() }
            scope.cancel()
        }
    }

    private fun sampleComment(): TimelineComment =
        TimelineComment(
            id = "c-101",
            databaseId = 101L,
            authorLogin = "alice",
            body = "Original comment",
            createdAtRelative = "2m ago",
        )

    private fun sampleIssue(): IssueDetail =
        IssueDetail(
            owner = "acme",
            repo = "lithub",
            number = 42,
            title = "Split issue draft stateflows",
            body = "Issue description",
            state = "OPEN",
            author = "alice",
            viewerCanEdit = true,
            comments = listOf(sampleComment()),
        )

    private fun createHarness(): TestHarness {
        val repo = FakeIssueRepository(sampleIssue())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = IssueDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val harness = TestHarness(repo = repo, vm = vm, scope = scope)
        vm.bind("acme", "lithub", 42)
        return harness
    }

    @Test
    fun typingInAllFourDraftFields_emitsZeroUiStateUpdates_andIsolatesCollectors() {
        val h = createHarness()
        try {
            val vm = h.vm

            // 1. Comment draft
            val uiBeforeComment = h.uiStateEmissions.size
            val editTitleBeforeComment = h.editTitleEmissions.size
            val editBodyBeforeComment = h.editBodyEmissions.size
            val editCommentBeforeComment = h.editCommentEmissions.size

            vm.updateCommentDraft("H")
            vm.updateCommentDraft("Hello")
            vm.updateCommentDraft("Hello world")

            assertEquals(uiBeforeComment, h.uiStateEmissions.size)
            assertEquals(editTitleBeforeComment, h.editTitleEmissions.size)
            assertEquals(editBodyBeforeComment, h.editBodyEmissions.size)
            assertEquals(editCommentBeforeComment, h.editCommentEmissions.size)
            assertEquals("Hello world", vm.commentDraft.value)

            // 2 & 3. Edit issue title & body drafts
            vm.openEditSheet()
            val uiBeforeIssueEdit = h.uiStateEmissions.size
            val commentBeforeIssueEdit = h.commentEmissions.size
            val editCommentBeforeIssueEdit = h.editCommentEmissions.size

            vm.updateEditTitle("Updated title")
            vm.updateEditTitle("Updated title!")
            vm.updateEditBody("Updated body")
            vm.updateEditBody("Updated body!")

            assertEquals(uiBeforeIssueEdit, h.uiStateEmissions.size)
            assertEquals(commentBeforeIssueEdit, h.commentEmissions.size)
            assertEquals(editCommentBeforeIssueEdit, h.editCommentEmissions.size)
            assertEquals("Updated title!", vm.editTitleDraft.value)
            assertEquals("Updated body!", vm.editBodyDraft.value)

            // 4. Edit comment draft
            vm.openEditComment(sampleComment())
            val uiBeforeCommentEdit = h.uiStateEmissions.size
            val editTitleBeforeCommentEdit = h.editTitleEmissions.size
            val editBodyBeforeCommentEdit = h.editBodyEmissions.size

            vm.updateEditCommentDraft("Original comment!")
            vm.updateEditCommentDraft("Original comment!!")

            assertEquals(uiBeforeCommentEdit, h.uiStateEmissions.size)
            assertEquals(editTitleBeforeCommentEdit, h.editTitleEmissions.size)
            assertEquals(editBodyBeforeCommentEdit, h.editBodyEmissions.size)
            assertEquals("Original comment!!", vm.editCommentDraft.value)
        } finally {
            h.close()
        }
    }

    @Test
    fun booleanDraftFlags_onlyEmitOnTransitions() {
        val h = createHarness()
        try {
            val vm = h.vm

            // hasCommentDraft starts false
            assertEquals(listOf(false), h.hasCommentDraftEmissions)

            vm.updateCommentDraft("   ")
            assertEquals(listOf(false), h.hasCommentDraftEmissions)

            vm.updateCommentDraft("a")
            vm.updateCommentDraft("ab")
            vm.updateCommentDraft("abc")
            assertEquals(listOf(false, true), h.hasCommentDraftEmissions)

            vm.updateCommentDraft("   ")
            vm.updateCommentDraft("")
            assertEquals(listOf(false, true, false), h.hasCommentDraftEmissions)

            // hasUnsavedIssueEdit starts false
            assertEquals(listOf(false), h.hasUnsavedIssueEditEmissions)

            vm.openEditSheet()
            assertEquals(listOf(false), h.hasUnsavedIssueEditEmissions)

            vm.updateEditTitle("Changed title")
            vm.updateEditBody("Changed body")
            assertEquals(listOf(false, true), h.hasUnsavedIssueEditEmissions)

            vm.updateEditTitle(sampleIssue().title)
            vm.updateEditBody(sampleIssue().body)
            assertEquals(listOf(false, true, false), h.hasUnsavedIssueEditEmissions)

            vm.updateEditBody("Changed again")
            assertEquals(listOf(false, true, false, true), h.hasUnsavedIssueEditEmissions)

            vm.dismissEditSheet()
            assertEquals(listOf(false, true, false, true, false), h.hasUnsavedIssueEditEmissions)

            // hasUnsavedCommentEdit starts false
            assertEquals(listOf(false), h.hasUnsavedCommentEditEmissions)

            val comment = sampleComment()
            vm.openEditComment(comment)
            assertEquals(listOf(false), h.hasUnsavedCommentEditEmissions)

            vm.updateEditCommentDraft("Original comment 1")
            vm.updateEditCommentDraft("Original comment 12")
            assertEquals(listOf(false, true), h.hasUnsavedCommentEditEmissions)

            vm.updateEditCommentDraft(comment.body)
            assertEquals(listOf(false, true, false), h.hasUnsavedCommentEditEmissions)

            vm.updateEditCommentDraft("Changed again")
            assertEquals(listOf(false, true, false, true), h.hasUnsavedCommentEditEmissions)

            vm.dismissEditComment()
            assertEquals(listOf(false, true, false, true, false), h.hasUnsavedCommentEditEmissions)
        } finally {
            h.close()
        }
    }

    @Test
    fun bindToDifferentIssue_resetsAllFourDraftFlowsAndFlags() {
        val h = createHarness()
        try {
            val vm = h.vm
            vm.updateCommentDraft("comment draft")
            vm.openEditSheet()
            vm.updateEditTitle("edited title")
            vm.updateEditBody("edited body")
            vm.openEditComment(sampleComment())
            vm.updateEditCommentDraft("edited comment")

            assertTrue(vm.hasCommentDraft.value)
            assertTrue(vm.hasUnsavedIssueEdit.value)
            assertTrue(vm.hasUnsavedCommentEdit.value)

            vm.bind("acme", "lithub", 99)

            assertEquals("", vm.commentDraft.value)
            assertEquals("", vm.editTitleDraft.value)
            assertEquals("", vm.editBodyDraft.value)
            assertEquals("", vm.editCommentDraft.value)
            assertFalse(vm.hasCommentDraft.value)
            assertFalse(vm.hasUnsavedIssueEdit.value)
            assertFalse(vm.hasUnsavedCommentEdit.value)
        } finally {
            h.close()
        }
    }

    @Test
    fun commentActions_andSubmissionOutcomes_updateDedicatedDraftFlow() {
        val h = createHarness()
        try {
            val vm = h.vm

            // Quote reply and mention reply update commentDraft
            vm.quoteReply("Quoted line")
            assertEquals(formatQuoteReply("Quoted line"), vm.commentDraft.value)
            assertTrue(vm.hasCommentDraft.value)

            vm.startReply("bob")
            assertTrue(vm.commentDraft.value.contains("@bob"))

            // Failed comment submission preserves commentDraft
            h.repo.postCommentResult = Result.failure(IOException("offline"))
            val draftBeforeFail = vm.commentDraft.value
            vm.postComment()
            assertEquals(draftBeforeFail, vm.commentDraft.value)

            // Successful comment submission clears commentDraft
            h.repo.postCommentResult = Result.success(sampleComment())
            vm.postComment()
            assertEquals("", vm.commentDraft.value)
            assertFalse(vm.hasCommentDraft.value)
        } finally {
            h.close()
        }
    }

    @Test
    fun staleCallbacksFromPreviousIssue_doNotClearNewIssueDrafts() {
        val h = createHarness()
        try {
            val vm = h.vm
            val postGate = CompletableDeferred<Result<TimelineComment>>()
            val updateIssueGate = CompletableDeferred<Result<IssueDetail>>()
            val updateCommentGate = CompletableDeferred<Result<TimelineComment>>()
            h.repo.postCommentDeferred = postGate
            h.repo.updateIssueDeferred = updateIssueGate
            h.repo.updateCommentDeferred = updateCommentGate

            // Start in-flight comment post, issue edit save, and comment edit save on issue #42
            vm.updateCommentDraft("Old issue comment")
            vm.postComment()
            vm.openEditSheet()
            vm.updateEditTitle("Old issue edited title")
            vm.saveIssueEdit()
            vm.openEditComment(sampleComment())
            vm.updateEditCommentDraft("Old issue edited comment")
            vm.saveCommentEdit()

            // Switch to issue #99 and type new drafts
            vm.bind("acme", "lithub", 99)
            vm.updateCommentDraft("New issue comment")
            vm.openEditSheet()
            vm.updateEditTitle("New issue title")
            vm.updateEditBody("New issue body")
            vm.openEditComment(sampleComment())
            vm.updateEditCommentDraft("New issue edited comment")

            // Complete stale callbacks from issue #42
            postGate.complete(Result.success(sampleComment()))
            updateIssueGate.complete(Result.success(sampleIssue().copy(title = "Old issue edited title")))
            updateCommentGate.complete(Result.success(sampleComment().copy(body = "Old issue edited comment")))

            // New issue's drafts remain intact
            assertEquals("New issue comment", vm.commentDraft.value)
            assertEquals("New issue title", vm.editTitleDraft.value)
            assertEquals("New issue body", vm.editBodyDraft.value)
            assertEquals("New issue edited comment", vm.editCommentDraft.value)
            assertTrue(vm.hasCommentDraft.value)
            assertTrue(vm.hasUnsavedIssueEdit.value)
            assertTrue(vm.hasUnsavedCommentEdit.value)
        } finally {
            h.close()
        }
    }
}

private fun unimplementedIssueRepo(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected call to LitHubRepository.${method.name}")
    } as LitHubRepository

private fun unimplementedIssueAuth(): AuthRepository =
    Proxy.newProxyInstance(
        AuthRepository::class.java.classLoader,
        arrayOf(AuthRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected call to AuthRepository.${method.name}")
    } as AuthRepository
