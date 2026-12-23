package com.lithub.android.profile.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.SavedReply
import dagger.hilt.android.lifecycle.HiltViewModel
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
    val statusMessage: String? = null,
)

@HiltViewModel
class SavedRepliesViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SavedRepliesUiState> = combine(
        repository.observeSavedReplies(),
        statusMessage,
    ) { replies, message ->
        SavedRepliesUiState(
            savedReplies = replies,
            statusMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SavedRepliesUiState(),
    )

    fun saveSavedReply(title: String, body: String, id: Long = 0L) {
        val trimmedTitle = title.trim()
        val trimmedBody = body.trim()
        if (trimmedTitle.isEmpty() || trimmedBody.isEmpty()) return
        viewModelScope.launch {
            repository.saveSavedReply(title = trimmedTitle, body = trimmedBody, id = id)
                .onSuccess {
                    statusMessage.value = "Saved reply stored on this device"
                }
                .onFailure {
                    statusMessage.value = "Could not save reply"
                }
        }
    }

    fun deleteSavedReply(id: Long) {
        viewModelScope.launch {
            repository.deleteSavedReply(id)
                .onSuccess {
                    statusMessage.value = "Saved reply deleted"
                }
                .onFailure {
                    statusMessage.value = "Could not delete reply"
                }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
