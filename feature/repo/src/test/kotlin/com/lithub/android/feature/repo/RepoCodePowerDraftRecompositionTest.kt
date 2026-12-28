package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoCodePowerDraftRecompositionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun typingInFinderAndEditor_causesZeroRootRecompositions() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = RepoCodePowerViewModel(noopRepo(), customScope = scope)
            vm.openFinder(owner = "xihale", repo = "lithub", ref = "main", initialMode = CodeFinderMode.CODE_SEARCH)
            vm.openEditFileSheet(path = "src/App.kt", content = "val a = 1", knownSha = "sha1")
            var rootRecompositions = 0

            composeRule.setContent {
                LitHubTheme {
                    FinderAndEditorRootHost(vm = vm, onRootRecompose = { rootRecompositions++ })
                }
            }

            composeRule.waitForIdle()
            val baselineRoot = rootRecompositions

            repeat(10) { i ->
                vm.setCodeQuery("query-$i")
                vm.setFileQuery("file-$i")
                vm.updateEditContent("val a = $i")
                vm.updateEditCommitMessage("msg-$i")
                vm.updateEditNewBranchName("branch-$i")
                vm.updateEditPrTitle("pr-$i")
                vm.updateEditPrBody("body-$i")
                composeRule.waitForIdle()
            }

            assertEquals(baselineRoot, rootRecompositions)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun typingInCommitCommentComposer_causesZeroSiblingDiffRecompositions() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = RepoCodePowerViewModel(noopRepo(), customScope = scope)
            vm.updateCommitCommentDraft("a")
            var diffSectionRecompositions = 0
            var rootRecompositions = 0

            composeRule.setContent {
                LitHubTheme {
                    CommitComposerHost(
                        vm = vm,
                        commitDetail = sampleCommitDetail(),
                        onRootRecompose = { rootRecompositions++ },
                        onDiffRecompose = { diffSectionRecompositions++ },
                    )
                }
            }

            composeRule.waitForIdle()
            val baselineRoot = rootRecompositions
            val baselineDiff = diffSectionRecompositions

            repeat(15) { i ->
                vm.updateCommitCommentDraft("a" + "x".repeat(i + 1))
                composeRule.waitForIdle()
            }

            assertEquals(baselineRoot, rootRecompositions)
            assertEquals(baselineDiff, diffSectionRecompositions)
        } finally {
            scope.cancel()
        }
    }
}

@Composable
private fun FinderAndEditorRootHost(
    vm: RepoCodePowerViewModel,
    onRootRecompose: () -> Unit,
) {
    val powerState by vm.uiState.collectAsStateWithLifecycle()
    SideEffect { onRootRecompose() }
    Column {
        Text(text = "root:${powerState.finderMode.name}")
        CodeFinderSheet(
            owner = "xihale",
            repoName = "lithub",
            branch = "main",
            state = powerState,
            fileQueryFlow = vm.fileQuery,
            codeQueryFlow = vm.codeQuery,
            onSelectMode = {},
            onFileQueryChange = vm::setFileQuery,
            onCodeQueryChange = vm::setCodeQuery,
            onSubmitCodeSearch = {},
            onRetryTree = {},
            onOpenFilePath = { _, _ -> },
            onDismiss = {},
        )
        RepoCodeEditSheet(
            baseBranch = "main",
            state = powerState.editSheet,
            draftFlows = vm.editDraftFlows,
            onPathChange = vm::updateEditPath,
            onContentChange = vm::updateEditContent,
            onCommitMessageChange = vm::updateEditCommitMessage,
            onCommitTargetChange = vm::updateEditCommitTarget,
            onNewBranchNameChange = vm::updateEditNewBranchName,
            onPrTitleChange = vm::updateEditPrTitle,
            onPrBodyChange = vm::updateEditPrBody,
            onSubmit = {},
            onDismiss = {},
            onKeepEditing = {},
            onConfirmDiscard = {},
        )
    }
}

@Composable
private fun CommitComposerHost(
    vm: RepoCodePowerViewModel,
    commitDetail: CommitDetail,
    onRootRecompose: () -> Unit,
    onDiffRecompose: () -> Unit,
) {
    val powerState by vm.uiState.collectAsStateWithLifecycle()
    val hasDraft by vm.hasCommitCommentDraft.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    SideEffect { onRootRecompose() }
    Column {
        Text(text = "hasDraft=$hasDraft")
        SideEffect { onDiffRecompose() }
        Text(text = commitDetail.summary.shortSha)
        CommitCommentComposerBottomBar(
            draftFlow = vm.commitCommentDraft,
            isPosting = powerState.isPostingCommitComment,
            errorMessage = null,
            focusRequester = focusRequester,
            savedReplies = persistentListOf(),
            onOpenSavedRepliesSettings = null,
            suggestions = emptyList(),
            isLoadingSuggestions = false,
            onTriggerChanged = {},
            baseWebUrl = null,
            onLinkClick = null,
            onUserClick = {},
            onDraftChange = vm::updateCommitCommentDraft,
            onSubmit = {},
        )
    }
}

private fun sampleCommitDetail(): CommitDetail =
    CommitDetail(
        summary =
            CommitSummary(
                sha = "abc1234567890",
                shortSha = "abc1234",
                messageHeadline = "Initial commit",
                authorName = "Octocat",
                authorLogin = "octocat",
                authoredAt = "2026-01-01T00:00:00Z",
            ),
        additions = 1,
        deletions = 0,
        files = emptyList(),
    )

private fun noopRepo(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
    } as LitHubRepository
