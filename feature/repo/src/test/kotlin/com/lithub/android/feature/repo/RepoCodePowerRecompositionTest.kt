package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.RepoContentItem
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
class RepoCodePowerRecompositionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codeBrowserRoot_recordsZeroRecompositionsPerCharacterTypedInEditSheetAndFinder() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel = RepoCodePowerViewModel(repository = noopRecompRepo(), customScope = scope)
        var rootRecompositions = 0

        try {
            composeRule.setContent {
                LitHubTheme {
                    val powerState by powerViewModel.uiState.collectAsStateWithLifecycle()
                    SideEffect { rootRecompositions++ }
                    Column {
                        Text(text = "root:${powerState.isFinderOpen}:${powerState.editSheet.isOpen}")
                        RepoCodeEditSheet(
                            baseBranch = "main",
                            state = powerState.editSheet,
                            pathFlow = powerViewModel.editPath,
                            contentFlow = powerViewModel.editContent,
                            commitMessageFlow = powerViewModel.editCommitMessage,
                            newBranchNameFlow = powerViewModel.editNewBranchName,
                            prTitleFlow = powerViewModel.editPrTitle,
                            prBodyFlow = powerViewModel.editPrBody,
                            hasUnsavedChangesFlow = powerViewModel.hasUnsavedEditChanges,
                            onPathChange = powerViewModel::updateEditPath,
                            onContentChange = powerViewModel::updateEditContent,
                            onCommitMessageChange = powerViewModel::updateEditCommitMessage,
                            onCommitTargetChange = powerViewModel::updateEditCommitTarget,
                            onNewBranchNameChange = powerViewModel::updateEditNewBranchName,
                            onPrTitleChange = powerViewModel::updateEditPrTitle,
                            onPrBodyChange = powerViewModel::updateEditPrBody,
                            onSubmit = {},
                            onDismiss = powerViewModel::requestDismissEditSheet,
                            onKeepEditing = powerViewModel::keepEditingEditSheet,
                            onConfirmDiscard = powerViewModel::dismissEditSheet,
                        )
                    }
                }
            }

            // Open edit sheet and settle initial composition
            composeRule.runOnIdle {
                powerViewModel.openEditFileSheet(path = "src/App.kt", content = "val x = 1", knownSha = "sha1")
            }
            composeRule.waitForIdle()
            val baselineRoot = rootRecompositions

            // Type 10 characters across content, commitMessage, newBranchName, prTitle, prBody, fileQuery, codeQuery
            repeat(10) { i ->
                composeRule.runOnIdle {
                    powerViewModel.updateEditContent("val x = $i")
                    powerViewModel.updateEditCommitMessage("Update App $i")
                    powerViewModel.updateEditNewBranchName("patch-$i")
                    powerViewModel.updateEditPrTitle("PR $i")
                    powerViewModel.updateEditPrBody("Body $i")
                    powerViewModel.setFileQuery("app$i")
                    powerViewModel.setCodeQuery("fun$i")
                }
                composeRule.waitForIdle()
            }

            assertEquals(baselineRoot, rootRecompositions)
            composeRule.onNodeWithText("val x = 9").assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun codeBrowserScreen_updatesFinderAndEditSheetWithoutError() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel = RepoCodePowerViewModel(repository = noopRecompRepo(), customScope = scope)
        val browserState =
            RepoCodeBrowserState(
                currentPath = "src/App.kt",
                entries = persistentListOf(RepoContentItem(name = "App.kt", path = "src/App.kt", type = "file")),
                selectedFile =
                    CodeFile(
                        repoFullName = "xihale/lithub",
                        branch = "main",
                        path = "src/App.kt",
                        language = "kotlin",
                        lines = listOf("fun main() = Unit"),
                    ),
                isLoading = false,
            )

        try {
            composeRule.setContent {
                LitHubTheme {
                    CodeBrowserScreen(
                        owner = "xihale",
                        repoName = "lithub",
                        branch = "main",
                        browserState = browserState,
                        canEditCode = true,
                        onNavigateUp = {},
                        onNavigateToPath = {},
                        onOpenItem = {},
                        onRetry = {},
                        onRefresh = {},
                        onCopyFile = {},
                        onOpenInBrowser = {},
                        powerViewModel = powerViewModel,
                    )
                }
            }

            composeRule.runOnIdle {
                powerViewModel.openEditFileSheet(path = "src/App.kt", content = "fun main() = Unit", knownSha = "sha1")
            }
            composeRule.waitForIdle()

            composeRule.runOnIdle {
                powerViewModel.updateEditContent("fun main() { println(1) }")
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("fun main() { println(1) }").assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun commitCommentRoot_recordsZeroRecompositionsPerCharacterAfterNonBlankTransition() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel = RepoCodePowerViewModel(repository = noopRecompRepo(), customScope = scope)
        var rootRecompositions = 0
        var composerRecompositions = 0

        try {
            composeRule.setContent {
                LitHubTheme {
                    val powerState by powerViewModel.uiState.collectAsStateWithLifecycle()
                    val hasDraft by powerViewModel.hasCommitCommentDraft.collectAsStateWithLifecycle()
                    SideEffect { rootRecompositions++ }
                    Column {
                        Text(text = "diff:hasDraft=$hasDraft:posting=${powerState.isPostingCommitComment}")
                        IsolatedCommitDraftProbe(
                            powerViewModel = powerViewModel,
                            onRecompose = { composerRecompositions++ },
                        )
                    }
                }
            }

            composeRule.waitForIdle()
            // First non-blank char transitions hasDraft false -> true (1 expected root update)
            composeRule.runOnIdle { powerViewModel.updateCommitCommentDraft("H") }
            composeRule.waitForIdle()
            val baselineRoot = rootRecompositions
            val baselineComposer = composerRecompositions

            // Subsequent characters must NOT recompose root/diff, only the isolated composer leaf
            val text = "Hello world!"
            for (len in 2..text.length) {
                composeRule.runOnIdle {
                    powerViewModel.updateCommitCommentDraft(text.substring(0, len))
                }
                composeRule.waitForIdle()
            }

            assertEquals(baselineRoot, rootRecompositions)
            assertEquals(baselineComposer + (text.length - 1), composerRecompositions)
            composeRule.onNodeWithText(text).assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }
}

@androidx.compose.runtime.Composable
private fun IsolatedCommitDraftProbe(
    powerViewModel: RepoCodePowerViewModel,
    onRecompose: () -> Unit,
) {
    val draft by powerViewModel.commitCommentDraft.collectAsStateWithLifecycle()
    SideEffect { onRecompose() }
    Text(text = draft)
}

private fun noopRecompRepo(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
    } as LitHubRepository
