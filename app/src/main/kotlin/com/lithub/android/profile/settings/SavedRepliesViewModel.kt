package com.lithub.android.profile.settings

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.R
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.SavedReply
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SavedRepliesUiState(
    val savedReplies: List<SavedReply> = emptyList(),
    val statusMessage: UiText? = null,
    val pendingUndoSavedReply: SavedReply? = null,
)

@HiltViewModel
class SavedRepliesViewModel
    @VisibleForTesting
    internal constructor(
        private val repository: LitHubRepository,
        private val customScope: CoroutineScope?,
    ) : ViewModel() {
        @Inject
        constructor(
            repository: LitHubRepository,
        ) : this(
            repository = repository,
            customScope = null,
        )

        private val scope: CoroutineScope
            get() = customScope ?: viewModelScope

        private val statusMessage = MutableStateFlow<UiText?>(null)
        private val pendingUndoSavedReply = MutableStateFlow<SavedReply?>(null)
        private val latestSavedReplies = MutableStateFlow<List<SavedReply>>(emptyList())

        val uiState: StateFlow<SavedRepliesUiState> =
            combine(
                repository.observeSavedReplies(),
                statusMessage,
                pendingUndoSavedReply,
            ) { replies, message, undoReply ->
                latestSavedReplies.value = replies
                SavedRepliesUiState(
                    savedReplies = replies,
                    statusMessage = message,
                    pendingUndoSavedReply = undoReply,
                )
            }.stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = SavedRepliesUiState(),
            )

        fun saveSavedReply(
            title: String,
            body: String,
            id: Long = 0L,
        ) {
            val trimmedTitle = title.trim()
            val trimmedBody = body.trim()
            if (trimmedTitle.isEmpty() || trimmedBody.isEmpty()) return
            scope.launch {
                repository.saveSavedReply(title = trimmedTitle, body = trimmedBody, id = id).fold(
                    onSuccess = {
                        statusMessage.value = UiText.StringResource(R.string.saved_reply_status_stored)
                    },
                    onFailure = {
                        statusMessage.value = UiText.StringResource(R.string.saved_reply_status_save_failed)
                    },
                )
            }
        }

        fun deleteSavedReply(id: Long) {
            val deletedReply =
                latestSavedReplies.value.firstOrNull { it.id == id }
                    ?: uiState.value.savedReplies.firstOrNull { it.id == id }
            scope.launch {
                repository.deleteSavedReply(id).fold(
                    onSuccess = {
                        if (deletedReply != null) {
                            pendingUndoSavedReply.value = deletedReply
                        } else {
                            statusMessage.value = UiText.StringResource(R.string.saved_reply_status_deleted)
                        }
                    },
                    onFailure = {
                        statusMessage.value = UiText.StringResource(R.string.saved_reply_status_delete_failed)
                    },
                )
            }
        }

        fun undoDeleteSavedReply() {
            val reply = pendingUndoSavedReply.value ?: return
            pendingUndoSavedReply.value = null
            saveSavedReply(title = reply.title, body = reply.body)
        }

        fun clearPendingUndoSavedReply() {
            pendingUndoSavedReply.value = null
        }

        fun clearStatusMessage() {
            statusMessage.value = null
        }
    }
