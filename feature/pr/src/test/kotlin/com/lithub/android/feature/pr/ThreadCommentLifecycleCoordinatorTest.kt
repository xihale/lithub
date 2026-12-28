package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.TimelineComment
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class ThreadCommentLifecycleCoordinatorTest {
    private class FakeCommentRepo : LitHubRepository by unimplementedRepo {
        var updateGate: CompletableDeferred<Result<TimelineComment>>? = null
        var deleteGate: CompletableDeferred<Result<Unit>>? = null
        val updatedCalls = mutableListOf<Pair<Long, String>>()
        val deletedIds = mutableListOf<Long>()

        override suspend fun updateIssueComment(
            owner: String,
            repo: String,
            commentId: Long,
            body: String,
        ): Result<TimelineComment> {
            updatedCalls += commentId to body
            return updateGate?.await()
                ?: Result.success(sampleComment(id = commentId, body = body))
        }

        override suspend fun deleteIssueComment(
            owner: String,
            repo: String,
            commentId: Long,
        ): Result<Unit> {
            deletedIds += commentId
            return deleteGate?.await() ?: Result.success(Unit)
        }
    }

    @Test
    fun editLifecycle_guardsAuthorDiscardDialogAndSaves() {
        val repo = FakeCommentRepo()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = ThreadCommentLifecycleCoordinator(repo, scope)
        val saved = mutableListOf<Triple<Long, String, UiText>>()
        try {
            val otherAuthor = sampleComment(id = 10L, authorLogin = "bob", body = "hi")
            coordinator.openEditComment(otherAuthor, currentUserLogin = "octocat")
            assertNull(coordinator.state.value.editingCommentId)

            val own = sampleComment(id = 11L, authorLogin = "OctoCat", body = "original")
            coordinator.openEditComment(own, currentUserLogin = "octocat")
            assertEquals(11L, coordinator.state.value.editingCommentId)
            assertEquals("original", coordinator.editCommentDraft.value)
            assertFalse(coordinator.hasUnsavedCommentEdit.value)

            // Dirty draft triggers discard dialog; resolveEditCommentDiscard(discard = false) clears it
            coordinator.updateEditCommentDraft("edited body")
            assertTrue(coordinator.hasUnsavedCommentEdit.value)
            coordinator.requestDismissEditComment()
            assertTrue(coordinator.state.value.showEditCommentDiscardDialog)
            coordinator.resolveEditCommentDiscard(discard = false)
            assertFalse(coordinator.state.value.showEditCommentDiscardDialog)

            coordinator.saveCommentEdit(
                request = ThreadCommentMutationRequest("acme", "lithub", isActiveThread = { true }),
                callbacks =
                    ThreadCommentEditCallbacks(
                        onSaved = { id, body, msg -> saved += Triple(id, body, msg) },
                        onError = { error("Unexpected error: $it") },
                    ),
            )
            assertNull(coordinator.state.value.editingCommentId)
            assertFalse(coordinator.state.value.isSavingCommentEdit)
            assertEquals("", coordinator.editCommentDraft.value)
            assertEquals(
                listOf(Triple(11L, "edited body", UiText.StringResource(R.string.pr_comment_updated))),
                saved,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun staleThreadKey_ignoresLateEditAndDeleteCompletions() {
        val repo = FakeCommentRepo()
        val updateGate = CompletableDeferred<Result<TimelineComment>>()
        val deleteGate = CompletableDeferred<Result<Unit>>()
        repo.updateGate = updateGate
        repo.deleteGate = deleteGate
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = ThreadCommentLifecycleCoordinator(repo, scope)
        var activeThread = 1
        var callbackCount = 0
        try {
            val comment = sampleComment(id = 21L, authorLogin = "octocat", body = "old")
            coordinator.openEditComment(comment, "octocat")
            coordinator.updateEditCommentDraft("new")
            coordinator.saveCommentEdit(
                request = ThreadCommentMutationRequest("acme", "lithub", isActiveThread = { activeThread == 1 }),
                callbacks =
                    ThreadCommentEditCallbacks(
                        onSaved = { _, _, _ -> callbackCount++ },
                        onError = { callbackCount++ },
                    ),
            )
            activeThread = 2
            coordinator.reset()
            updateGate.complete(Result.success(sampleComment(id = 21L, body = "new")))
            assertEquals(0, callbackCount)

            coordinator.requestDeleteComment(comment, "octocat")
            coordinator.confirmDeleteComment(
                request = ThreadCommentMutationRequest("acme", "lithub", isActiveThread = { activeThread == 2 }),
                callbacks =
                    ThreadCommentDeleteCallbacks(
                        onDeleted = { _, _ -> callbackCount++ },
                        onError = { callbackCount++ },
                    ),
            )
            activeThread = 3
            coordinator.reset()
            deleteGate.complete(Result.failure(IOException("boom")))
            assertEquals(0, callbackCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun toggleTaskCheckbox_optimisticConfirmAndRollbackAndDedup() {
        val repo = FakeCommentRepo()
        val gate = CompletableDeferred<Result<TimelineComment>>()
        repo.updateGate = gate
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = ThreadCommentLifecycleCoordinator(repo, scope)
        val optimistic = mutableListOf<Pair<Long, String>>()
        val confirmed = mutableListOf<Pair<Long, String>>()
        val rollbacks = mutableListOf<Pair<Long, GitHubError>>()
        try {
            val comment = sampleComment(id = 31L, authorLogin = "octocat", body = "- [ ] ship it")
            val request =
                ThreadCommentTaskToggleRequest(
                    owner = "acme",
                    repo = "lithub",
                    comment = comment,
                    currentUserLogin = "octocat",
                    currentBody = comment.body,
                    checkboxIndex = 0,
                    checked = true,
                    isActiveThread = { true },
                )
            val callbacks =
                ThreadCommentTaskToggleCallbacks(
                    onOptimisticBody = { id, body -> optimistic += id to body },
                    onConfirmedBody = { id, body -> confirmed += id to body },
                    onRollback = { id, err -> rollbacks += id to err },
                )

            coordinator.toggleCommentTaskCheckbox(request, callbacks)
            // Duplicate in-flight toggle is ignored
            coordinator.toggleCommentTaskCheckbox(request, callbacks)
            assertEquals(1, optimistic.size)
            assertEquals(31L to "- [x] ship it", optimistic.single())
            assertEquals(1, repo.updatedCalls.size)

            gate.complete(Result.failure(IOException("offline")))
            assertEquals(1, rollbacks.size)
            assertTrue(confirmed.isEmpty())

            // After completion, subsequent toggle is allowed and confirms
            repo.updateGate = null
            coordinator.toggleCommentTaskCheckbox(request, callbacks)
            assertEquals(listOf(31L to "- [x] ship it"), confirmed)
        } finally {
            scope.cancel()
        }
    }

    private companion object {
        private fun sampleComment(
            id: Long,
            authorLogin: String = "octocat",
            body: String = "hello",
        ): TimelineComment =
            TimelineComment(
                id = id.toString(),
                authorLogin = authorLogin,
                body = body,
                createdAtRelative = "just now",
                databaseId = id,
            )

        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected call: ${method.name}")
            } as LitHubRepository
    }
}
