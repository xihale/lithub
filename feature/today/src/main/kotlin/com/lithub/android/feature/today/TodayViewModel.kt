package com.lithub.android.feature.today

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class TodayUiState(
    val activePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val pinnedRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val recentActivity: ImmutableList<ActivityEvent> = persistentListOf(),
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val isQuickActionSheetOpen: Boolean = false,
    val quickFeedbackMessage: String? = null,
    val isLoading: Boolean = true,
) {
    val openPrCount: Int get() = activePullRequests.size
}

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val isQuickActionSheetOpen = MutableStateFlow(false)
    private val quickFeedbackMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TodayUiState> = combine(
        repository.observeActivePullRequests(),
        repository.observePinnedRepos(),
        repository.observeActivityEvents(),
        repository.observeThemeMode(),
        combine(isQuickActionSheetOpen, quickFeedbackMessage) { sheetOpen, feedback ->
            sheetOpen to feedback
        },
    ) { prs, repos, activity, themeMode, (sheetOpen, feedback) ->
        val openPrs = prs.filter { it.state == PrState.OPEN || it.state == PrState.DRAFT }
        TodayUiState(
            activePullRequests = openPrs.toImmutableList(),
            pinnedRepos = repos.toImmutableList(),
            recentActivity = activity.toImmutableList(),
            themeMode = themeMode,
            isQuickActionSheetOpen = sheetOpen,
            quickFeedbackMessage = feedback,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(),
    )

    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            val nextMode = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
            repository.setThemeMode(nextMode)
        }
    }

    fun openQuickActions() {
        isQuickActionSheetOpen.value = true
    }

    fun dismissQuickActions() {
        isQuickActionSheetOpen.value = false
    }

    fun onNewIssueSelected() {
        isQuickActionSheetOpen.value = false
        val defaultRepo = uiState.value.pinnedRepos.firstOrNull()?.fullName ?: "lithub/core"
        quickFeedbackMessage.value = "Draft issue started for $defaultRepo"
    }

    fun clearQuickFeedback() {
        quickFeedbackMessage.value = null
    }
}
