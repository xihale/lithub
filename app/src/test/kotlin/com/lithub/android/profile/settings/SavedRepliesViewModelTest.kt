package com.lithub.android.profile.settings

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.SavedReply
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class SavedRepliesViewModelTest {
    private class FakeSavedRepliesRepository(
        initialSavedReplies: List<SavedReply> = emptyList(),
    ) : LitHubRepository by unimplementedRepo {
        val savedRepliesFlow = MutableStateFlow(initialSavedReplies)
        val savedCalls = mutableListOf<Pair<String, String>>()
        val deletedIds = mutableListOf<Long>()

        override fun observeSavedReplies(): Flow<List<SavedReply>> = savedRepliesFlow

        override suspend fun deleteSavedReply(id: Long): Result<Unit> {
            deletedIds += id
            savedRepliesFlow.value = savedRepliesFlow.value.filterNot { it.id == id }
            return Result.success(Unit)
        }

        override suspend fun saveSavedReply(
            title: String,
            body: String,
            id: Long,
        ): Result<Long> {
            savedCalls += title to body
            val nextId = (savedRepliesFlow.value.maxOfOrNull { it.id } ?: 0L) + 1L
            savedRepliesFlow.value = savedRepliesFlow.value +
                SavedReply(
                    id = nextId,
                    title = title,
                    body = body,
                    updatedAtMs = 1L,
                )
            return Result.success(nextId)
        }

        private companion object {
            val unimplementedRepo: LitHubRepository =
                Proxy.newProxyInstance(
                    LitHubRepository::class.java.classLoader,
                    arrayOf(LitHubRepository::class.java),
                ) { _, method, _ ->
                    throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
                } as LitHubRepository
        }
    }

    @Test
    fun `deleteSavedReply exposes pendingUndoSavedReply and undoDeleteSavedReply restores via saveSavedReply`() {
        val original = SavedReply(id = 42L, title = "LGTM", body = "Looks good to me!", updatedAtMs = 100L)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val fakeRepo = FakeSavedRepliesRepository(initialSavedReplies = listOf(original))
        try {
            val vm = SavedRepliesViewModel(repository = fakeRepo, customScope = scope)
            val collector = scope.launch { vm.uiState.collect {} }

            vm.deleteSavedReply(original.id)

            assertEquals(listOf(42L), fakeRepo.deletedIds)
            assertEquals(original, vm.uiState.value.pendingUndoSavedReply)
            assertNull(
                "Should not emit duplicate statusMessage when undo snackbar is shown",
                vm.uiState.value.statusMessage,
            )
            assertTrue(
                vm.uiState.value.savedReplies
                    .isEmpty(),
            )

            vm.undoDeleteSavedReply()

            assertNull(vm.uiState.value.pendingUndoSavedReply)
            assertEquals(listOf("LGTM" to "Looks good to me!"), fakeRepo.savedCalls)
            assertEquals(1, vm.uiState.value.savedReplies.size)
            assertEquals(
                "LGTM",
                vm.uiState.value.savedReplies
                    .first()
                    .title,
            )
            assertEquals(
                "Looks good to me!",
                vm.uiState.value.savedReplies
                    .first()
                    .body,
            )

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }
}
