package com.lithub.android.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

enum class SearchScope(val label: String) {
    CODE("Code"),
    REPOS("Repos"),
    ISSUES("Issues"),
    PRS("PRs"),
}

data class CodeLineEntry(
    val lineNumber: Int,
    val content: String,
    val blameAuthor: String,
    val blameAge: String,
)

data class CodeSymbol(
    val name: String,
    val kind: String,
    val lineNumber: Int,
)

data class IssueSearchItem(
    val number: Int,
    val repoFullName: String,
    val title: String,
    val authorLogin: String,
    val updatedAtRelative: String,
    val isOpen: Boolean,
    val label: String,
)

data class SearchUiState(
    val query: String = "MaterialExpressiveTheme",
    val activeScope: SearchScope = SearchScope.CODE,
    val fileBreadcrumb: String = "lithub / core / ui / Theme.kt",
    val fileName: String = "Theme.kt",
    val codeLines: ImmutableList<CodeLineEntry> = SampleThemeCodeLines,
    val matchedLineNumbers: ImmutableSet<Int> = persistentSetOf(),
    val symbols: ImmutableList<CodeSymbol> = SampleThemeSymbols,
    val showBlame: Boolean = false,
    val focusedLineNumber: Int? = 25,
    val codeMatches: ImmutableList<CodeSearchMatch> = persistentListOf(),
    val repos: ImmutableList<RepoSummary> = persistentListOf(),
    val issues: ImmutableList<IssueSearchItem> = persistentListOf(),
    val pullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
) {
    val matchCount: Int
        get() = matchedLineNumbers.size

    val rawCodeText: String
        get() = codeLines.joinToString(separator = "\n") { it.content }
}

private val SampleThemeCodeLines: ImmutableList<CodeLineEntry> = persistentListOf(
    CodeLineEntry(1, "package com.lithub.android.core.ui", "maya", "5d"),
    CodeLineEntry(2, "", "maya", "5d"),
    CodeLineEntry(3, "import androidx.compose.foundation.isSystemInDarkTheme", "maya", "5d"),
    CodeLineEntry(4, "import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi", "maya", "2d"),
    CodeLineEntry(5, "import androidx.compose.material3.MaterialExpressiveTheme", "maya", "2d"),
    CodeLineEntry(6, "import androidx.compose.material3.MotionScheme", "maya", "2d"),
    CodeLineEntry(7, "import androidx.compose.material3.lightColorScheme", "alex", "6d"),
    CodeLineEntry(8, "import androidx.compose.runtime.Composable", "alex", "6d"),
    CodeLineEntry(9, "import androidx.compose.runtime.CompositionLocalProvider", "alex", "6d"),
    CodeLineEntry(10, "", "alex", "6d"),
    CodeLineEntry(11, "/**", "maya", "2d"),
    CodeLineEntry(12, " * LitHub Things 3 x Material 3 Expressive root theme.", "maya", "2d"),
    CodeLineEntry(13, " * Uses MaterialExpressiveTheme with calm tonal layering.", "maya", "2d"),
    CodeLineEntry(14, " */", "maya", "2d"),
    CodeLineEntry(15, "@OptIn(ExperimentalMaterial3ExpressiveApi::class)", "maya", "2d"),
    CodeLineEntry(16, "", "maya", "2d"),
    CodeLineEntry(17, "// Entry composable for all LitHub screens", "devon", "3d"),
    CodeLineEntry(18, "@Composable", "maya", "2d"),
    CodeLineEntry(19, "fun LitHubTheme(", "maya", "2d"),
    CodeLineEntry(20, "    darkTheme: Boolean = false,", "maya", "2d"),
    CodeLineEntry(21, "    dynamicColor: Boolean = true,", "maya", "2d"),
    CodeLineEntry(22, "    content: @Composable () -> Unit", "maya", "2d"),
    CodeLineEntry(23, ") {", "maya", "2d"),
    CodeLineEntry(24, "    // Apply expressive motion & surfaces", "maya", "2d"),
    CodeLineEntry(25, "    MaterialExpressiveTheme(", "maya", "2d"),
    CodeLineEntry(26, "        colorScheme = if (darkTheme) DarkPalette else LightPalette,", "alex", "4d"),
    CodeLineEntry(27, "        typography = LitHubTypography,", "alex", "4d"),
    CodeLineEntry(28, "        shapes = ExpressiveShapes,", "alex", "4d"),
    CodeLineEntry(29, "        motionScheme = MotionScheme.expressive(),", "maya", "2d"),
    CodeLineEntry(30, "        content = content", "alex", "4d"),
    CodeLineEntry(31, "    )", "maya", "2d"),
    CodeLineEntry(32, "}", "maya", "2d"),
    CodeLineEntry(33, "", "alex", "4d"),
    CodeLineEntry(34, "private val LightPalette = lightColorScheme(", "alex", "6d"),
    CodeLineEntry(35, "    primary = ThingsBlue,", "alex", "6d"),
    CodeLineEntry(36, "    background = ThingsLightCanvas,", "alex", "6d"),
    CodeLineEntry(37, "    surface = ThingsLightCanvas,", "alex", "6d"),
    CodeLineEntry(38, "    surfaceContainerLowest = ThingsLightCard,", "alex", "6d"),
    CodeLineEntry(39, ")", "alex", "6d"),
)

private val SampleThemeSymbols: ImmutableList<CodeSymbol> = persistentListOf(
    CodeSymbol(name = "LitHubTheme", kind = "fun", lineNumber = 19),
    CodeSymbol(name = "MaterialExpressiveTheme", kind = "call", lineNumber = 25),
    CodeSymbol(name = "LightPalette", kind = "val", lineNumber = 34),
)

private val SeedIssues: ImmutableList<IssueSearchItem> = persistentListOf(
    IssueSearchItem(
        number = 67,
        repoFullName = "lithub/compose-expressive-kit",
        title = "Align Things 3 hairline divider alpha to rgba(15, 23, 42, 0.07)",
        authorLogin = "alex",
        updatedAtRelative = "2h ago",
        isOpen = true,
        label = "design-system",
    ),
    IssueSearchItem(
        number = 54,
        repoFullName = "lithub/core",
        title = "Support MaterialExpressiveTheme dynamic color toggle in Settings",
        authorLogin = "maya",
        updatedAtRelative = "5h ago",
        isOpen = true,
        label = "md3-expressive",
    ),
    IssueSearchItem(
        number = 49,
        repoFullName = "lithub/offline-outbox",
        title = "Exponential backoff for queued PR review comments when offline",
        authorLogin = "devon",
        updatedAtRelative = "1d ago",
        isOpen = true,
        label = "offline-first",
    ),
    IssueSearchItem(
        number = 41,
        repoFullName = "lithub/mobile-diff-engine",
        title = "Preserve horizontal scroll offset across hunk collapse",
        authorLogin = "priya",
        updatedAtRelative = "3d ago",
        isOpen = false,
        label = "diff-viewer",
    ),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private data class ControlsState(
        val query: String = "MaterialExpressiveTheme",
        val activeScope: SearchScope = SearchScope.CODE,
        val showBlame: Boolean = false,
        val focusedLineNumber: Int? = 25,
    )

    private val controls = MutableStateFlow(ControlsState())

    private val reposFlow = controls.flatMapLatest { state ->
        repository.searchRepos(state.query)
    }

    private val codeMatchesFlow = controls.flatMapLatest { state ->
        repository.searchCode(state.query)
    }

    val uiState: StateFlow<SearchUiState> = combine(
        controls,
        reposFlow,
        codeMatchesFlow,
        repository.observeActivePullRequests(),
    ) { ctrl, repos, codeMatches, prs ->
        val trimmedQuery = ctrl.query.trim()
        val matchedLines = if (trimmedQuery.isEmpty()) {
            persistentSetOf()
        } else {
            SampleThemeCodeLines
                .filter { it.content.contains(trimmedQuery, ignoreCase = true) }
                .map { it.lineNumber }
                .toImmutableSet()
        }

        val filteredIssues = if (trimmedQuery.isEmpty()) {
            SeedIssues
        } else {
            SeedIssues.filter { issue ->
                issue.title.contains(trimmedQuery, ignoreCase = true) ||
                    issue.repoFullName.contains(trimmedQuery, ignoreCase = true) ||
                    issue.label.contains(trimmedQuery, ignoreCase = true) ||
                    "#${issue.number}".contains(trimmedQuery, ignoreCase = true)
            }.toImmutableList()
        }

        val filteredPrs = if (trimmedQuery.isEmpty()) {
            prs.toImmutableList()
        } else {
            prs.filter { pr ->
                pr.title.contains(trimmedQuery, ignoreCase = true) ||
                    pr.repoFullName.contains(trimmedQuery, ignoreCase = true) ||
                    pr.authorLogin.contains(trimmedQuery, ignoreCase = true) ||
                    pr.labels.any { it.contains(trimmedQuery, ignoreCase = true) } ||
                    "#${pr.number}".contains(trimmedQuery, ignoreCase = true)
            }.toImmutableList()
        }

        SearchUiState(
            query = ctrl.query,
            activeScope = ctrl.activeScope,
            codeLines = SampleThemeCodeLines,
            matchedLineNumbers = matchedLines,
            symbols = SampleThemeSymbols,
            showBlame = ctrl.showBlame,
            focusedLineNumber = ctrl.focusedLineNumber,
            codeMatches = codeMatches.toImmutableList(),
            repos = repos.toImmutableList(),
            issues = filteredIssues,
            pullRequests = filteredPrs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState(),
    )

    fun onQueryChange(newQuery: String) {
        controls.update { it.copy(query = newQuery) }
    }

    fun clearQuery() {
        controls.update { it.copy(query = "", focusedLineNumber = null) }
    }

    fun selectScope(scope: SearchScope) {
        controls.update { it.copy(activeScope = scope) }
    }

    fun toggleBlame() {
        controls.update { it.copy(showBlame = !it.showBlame) }
    }

    fun focusLine(lineNumber: Int) {
        controls.update { it.copy(focusedLineNumber = lineNumber) }
    }
}
