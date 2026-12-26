package com.lithub.android.core.designsystem.component

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubComposerGuardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun cleanComposer_dismissesImmediatelyWithoutDialog() {
        var discardCount = 0

        composeRule.setContent {
            LitHubTheme {
                val guardState =
                    rememberLitHubUnsavedChangesGuardState(
                        hasUnsavedChanges = false,
                        isSubmitting = false,
                        onDiscard = { discardCount++ },
                    )
                LitHubGuardedPredictiveBackContainer(state = guardState) {
                    Button(onClick = guardState::requestDismiss) {
                        Text("Close")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Close").performClick()
        assertEquals(1, discardCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun dirtyComposer_promptsOnDismiss_keepEditingPreserves_discardInvokesCallback() {
        var discardCount = 0
        var triggerBack: (() -> Unit)? = null

        composeRule.setContent {
            LitHubTheme {
                val backOwner = LocalOnBackPressedDispatcherOwner.current
                triggerBack = { backOwner?.onBackPressedDispatcher?.onBackPressed() }
                val guardState =
                    rememberLitHubUnsavedChangesGuardState(
                        hasUnsavedChanges = true,
                        isSubmitting = false,
                        onDiscard = { discardCount++ },
                    )
                LitHubGuardedPredictiveBackContainer(state = guardState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Button(onClick = guardState::requestDismiss) {
                            Text("Close")
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        assertEquals(0, discardCount)

        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
        assertEquals(0, discardCount)

        composeRule.runOnIdle { triggerBack?.invoke() }
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(1, discardCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun submittingComposer_suppressesDismissAndDialog() {
        var discardCount = 0
        var isSubmitting by mutableStateOf(true)

        composeRule.setContent {
            LitHubTheme {
                val guardState =
                    rememberLitHubUnsavedChangesGuardState(
                        hasUnsavedChanges = true,
                        isSubmitting = isSubmitting,
                        onDiscard = { discardCount++ },
                    )
                LitHubGuardedPredictiveBackContainer(state = guardState) {
                    Button(onClick = guardState::requestDismiss) {
                        Text("Close")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Close").performClick()
        assertEquals(0, discardCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun backGuardPrecedence_higherPriorityHandlerRunsBeforeDiscardDialog() {
        var immersiveActive by mutableStateOf(true)
        var discardCount = 0
        var triggerBack: (() -> Unit)? = null

        composeRule.setContent {
            LitHubTheme {
                val backOwner = LocalOnBackPressedDispatcherOwner.current
                triggerBack = { backOwner?.onBackPressedDispatcher?.onBackPressed() }
                val guardState =
                    rememberLitHubUnsavedChangesGuardState(
                        hasUnsavedChanges = true,
                        isSubmitting = false,
                        onDiscard = { discardCount++ },
                    )
                LitHubUnsavedChangesBackGuard(
                    state = guardState,
                    enabled = !immersiveActive,
                )
                LitHubBackHandler(
                    enabled = immersiveActive,
                    onBack = { immersiveActive = false },
                )
                Text(if (immersiveActive) "Immersive" else "Normal")
            }
        }

        assertTrue(immersiveActive)
        composeRule.runOnIdle { triggerBack?.invoke() }
        composeRule.waitForIdle()
        assertFalse(immersiveActive)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        composeRule.runOnIdle { triggerBack?.invoke() }
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(1, discardCount)
    }

    @Test
    fun discardDialogState_survivesConfigurationChange() {
        val restorationTester = StateRestorationTester(composeRule)

        restorationTester.setContent {
            LitHubTheme {
                val guardState =
                    rememberLitHubUnsavedChangesGuardState(
                        hasUnsavedChanges = true,
                        isSubmitting = false,
                        onDiscard = {},
                    )
                LitHubGuardedPredictiveBackContainer(state = guardState) {
                    Button(onClick = guardState::requestDismiss) {
                        Text("Close")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
    }
}
