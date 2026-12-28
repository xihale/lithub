package com.lithub.android.feature.pr

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DetailSharedHelpersTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun buildDetailThreadUrls_buildsIssuePullEnterpriseAndMalformedUrls() {
        val issueUrls =
            buildDetailThreadUrls(
                repoFullName = "xihale/lithub",
                number = 12,
                entityPathSegment = "issues",
                webBaseUrl = "https://github.com",
            )
        assertEquals("https://raw.githubusercontent.com/xihale/lithub/HEAD/", issueUrls.baseRawImageUrl)
        assertEquals("https://github.com/xihale/lithub/blob/HEAD/", issueUrls.baseWebUrl)
        assertEquals("https://github.com/xihale/lithub/issues/12", issueUrls.pageWebUrl)
        assertEquals("https://github.com/xihale/lithub/issues/12", issueUrls.fallbackPageWebUrl)
        assertEquals("https://github.com/xihale/lithub/blob/HEAD/", issueUrls.defaultBlobBaseUrl)

        val enterprisePrUrls =
            buildDetailThreadUrls(
                repoFullName = "acme/mobile",
                number = 99,
                entityPathSegment = "pull",
                webBaseUrl = "https://git.acme.internal/",
            )
        assertEquals("https://git.acme.internal/acme/mobile/raw/HEAD/", enterprisePrUrls.baseRawImageUrl)
        assertEquals("https://git.acme.internal/acme/mobile/blob/HEAD/", enterprisePrUrls.baseWebUrl)
        assertEquals("https://git.acme.internal/acme/mobile/pull/99", enterprisePrUrls.pageWebUrl)
        assertEquals("https://git.acme.internal/acme/mobile/pull/99", enterprisePrUrls.fallbackPageWebUrl)

        val malformedUrls =
            buildDetailThreadUrls(
                repoFullName = "invalid-repo",
                number = 7,
                entityPathSegment = "pull",
                webBaseUrl = "https://github.com/",
            )
        assertNull(malformedUrls.baseRawImageUrl)
        assertNull(malformedUrls.baseWebUrl)
        assertNull(malformedUrls.pageWebUrl)
        assertEquals("https://github.com/invalid-repo/pull/7", malformedUrls.fallbackPageWebUrl)
        assertNull(malformedUrls.defaultBlobBaseUrl)
    }

    @Test
    fun detailEditEntityBottomSheet_rendersMarkdownComposerPreviewAndRoutesLinks() {
        val openedUrls = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()
        val titleFlow = MutableStateFlow("Refactor PR detail helpers")
        val bodyFlow = MutableStateFlow("[PR 42](https://github.com/xihale/lithub/pull/42)\n\n@octocat")
        val unsavedFlow = MutableStateFlow(true)

        composeRule.setContent {
            LitHubTheme {
                DetailEditEntityBottomSheet(
                    titleRes = R.string.pr_edit_pr,
                    titleDraftFlow = titleFlow,
                    bodyDraftFlow = bodyFlow,
                    hasUnsavedChangesFlow = unsavedFlow,
                    isSaving = false,
                    showDiscardDialog = false,
                    onTitleChange = { titleFlow.value = it },
                    onBodyChange = { bodyFlow.value = it },
                    onDismiss = {},
                    onKeepEditing = {},
                    onConfirmDiscard = {},
                    onSave = {},
                    composerExtras =
                        DetailComposerExtras(
                            links =
                                DetailComposerLinkHandlers(
                                    baseWebUrl = "https://github.com/xihale/lithub/blob/HEAD",
                                    onOpenUrl = { openedUrls += it },
                                    onUserClick = { clickedUsers += it },
                                ),
                        ),
                )
            }
        }

        composeRule.onNodeWithText("Preview").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PR 42").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@octocat").assertIsDisplayed().performClick()

        assertEquals(listOf("https://github.com/xihale/lithub/pull/42"), openedUrls)
        assertEquals(listOf("octocat"), clickedUsers)
    }

    @Test
    fun detailCommentFullscreenComposerOverlay_guardsBackWhilePosting() {
        val draftFlow = MutableStateFlow("Looks good to me!")
        var isPosting by mutableStateOf(true)
        var collapseCount = 0

        composeRule.setContent {
            LitHubTheme {
                DetailCommentFullscreenComposerOverlay(
                    commentDraft = draftFlow,
                    subtitle = "xihale/lithub#42",
                    isPosting = isPosting,
                    cursorToStartRequestId = 0,
                    onDraftChange = { draftFlow.value = it },
                    onCollapse = { collapseCount++ },
                    onSend = {},
                )
            }
        }

        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertEquals(0, collapseCount)

        composeRule.runOnIdle {
            isPosting = false
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertEquals(1, collapseCount)
    }
}
