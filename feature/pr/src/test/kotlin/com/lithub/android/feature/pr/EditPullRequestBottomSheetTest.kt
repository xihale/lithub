package com.lithub.android.feature.pr

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.SavedReply
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EditPullRequestBottomSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun stubAuthRepo(): AuthRepository =
        Proxy.newProxyInstance(
            AuthRepository::class.java.classLoader,
            arrayOf(AuthRepository::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getAuthState" -> MutableStateFlow<AuthState>(AuthState.SignedOut)
                else -> throw UnsupportedOperationException("Unexpected call: ${method.name}")
            }
        } as AuthRepository

    private fun stubRepo(): LitHubRepository =
        Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "observeManualTrackedItems",
                "observeSavedReplies",
                -> flowOf(emptyList<Any>())
                else -> throw UnsupportedOperationException("Unexpected call: ${method.name}")
            }
        } as LitHubRepository

    @Test
    fun editPullRequestBottomSheet_usesMarkdownComposerAndLocksInputsWhileSaving() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel =
                PrDetailViewModel.createForTest(
                    repository = stubRepo(),
                    authRepository = stubAuthRepo(),
                    scope = scope,
                )
            viewModel.updateEditPrTitle("Improve composer parity")
            viewModel.updateEditPrBody("Initial **markdown** body")

            var isSaving by mutableStateOf(false)
            composeRule.setContent {
                LitHubTheme {
                    EditPullRequestBottomSheet(
                        viewModel = viewModel,
                        isSaving = isSaving,
                        showDiscardDialog = false,
                        savedReplies = listOf(SavedReply(id = 1L, title = "LGTM", body = "Looks good!")),
                    )
                }
            }

            composeRule.onNodeWithText("Write").assertIsDisplayed()
            composeRule.onNodeWithText("Preview").assertIsDisplayed()
            composeRule.onNodeWithContentDescription("Bold").assertIsEnabled()
            composeRule.onNodeWithContentDescription("Insert saved reply").assertIsEnabled()
            composeRule.onAllNodes(hasSetTextAction())[0].assertIsEnabled()

            composeRule.onNodeWithText("Preview").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithContentDescription("Bold").assertDoesNotExist()
            composeRule.onNodeWithText("Write").performClick()
            composeRule.waitForIdle()

            composeRule.runOnIdle { isSaving = true }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Improve composer parity").assertIsNotEnabled()
            composeRule.onNodeWithText("Initial **markdown** body").assertIsNotEnabled()
            composeRule.onNodeWithContentDescription("Bold").assertIsNotEnabled()
            composeRule.onNodeWithContentDescription("Insert saved reply").assertIsNotEnabled()
        } finally {
            scope.cancel()
        }
    }
}
