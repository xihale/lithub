package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RememberSyncedTextFieldStateTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun stringOverload_externalUpdate_replacesTextAndPlacesCursorAtEnd() {
        var value by mutableStateOf("hello")
        val emitted = mutableListOf<String>()
        lateinit var state: TextFieldState

        composeRule.setContent {
            state =
                rememberSyncedTextFieldState(
                    value = value,
                    onValueChange = { updated ->
                        emitted.add(updated)
                        value = updated
                    },
                )
        }
        composeRule.waitForIdle()

        assertEquals("hello", state.text.toString())
        assertTrue(emitted.isEmpty())

        composeRule.runOnIdle {
            value = "updated query"
        }
        composeRule.waitForIdle()

        assertEquals("updated query", state.text.toString())
        assertEquals(TextRange("updated query".length), state.selection)
        assertTrue(emitted.isEmpty())
    }

    @Test
    fun stringOverload_localEdit_forwardsToOnValueChange() {
        var value by mutableStateOf("hello")
        val emitted = mutableListOf<String>()
        lateinit var state: TextFieldState

        composeRule.setContent {
            state =
                rememberSyncedTextFieldState(
                    value = value,
                    onValueChange = { updated ->
                        emitted.add(updated)
                        value = updated
                    },
                )
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            state.edit {
                append(" world")
            }
        }
        composeRule.waitForIdle()

        assertEquals("hello world", value)
        assertEquals(listOf("hello world"), emitted)
    }

    @Test
    fun textFieldValueOverload_externalTextAndSelectionUpdate_syncsBoth() {
        var value by mutableStateOf(TextFieldValue("hello", TextRange(5)))
        lateinit var state: TextFieldState

        composeRule.setContent {
            state =
                rememberSyncedTextFieldState(
                    value = value,
                    onValueChange = { value = it },
                )
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            value = TextFieldValue("goodbye", TextRange(1, 4))
        }
        composeRule.waitForIdle()

        assertEquals("goodbye", state.text.toString())
        assertEquals(TextRange(1, 4), state.selection)
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Test
    fun textFieldValueOverload_selectionOnlyExternalUpdate_preservesUndoHistoryWithoutReplacingText() {
        var value by mutableStateOf(TextFieldValue("hello", TextRange(5)))
        lateinit var state: TextFieldState

        composeRule.setContent {
            state =
                rememberSyncedTextFieldState(
                    value = value,
                    onValueChange = { value = it },
                )
            BasicTextField(
                state = state,
                modifier = Modifier.testTag("synced_editor"),
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("synced_editor").performTextInput(" world")
        composeRule.waitForIdle()

        assertEquals("hello world", state.text.toString())
        assertTrue(state.undoState.canUndo)

        composeRule.runOnIdle {
            value = value.copy(selection = TextRange(0, 5))
        }
        composeRule.waitForIdle()

        assertEquals("hello world", state.text.toString())
        assertEquals(TextRange(0, 5), state.selection)
        assertTrue(
            "Selection-only external update should not rewrite text or clear undo history",
            state.undoState.canUndo,
        )
    }

    @Test
    fun textFieldValueOverload_outOfBoundsSelection_isClampedToTextLength() {
        var value by mutableStateOf(TextFieldValue("abc", TextRange(10, 20)))
        lateinit var state: TextFieldState

        composeRule.setContent {
            state =
                rememberSyncedTextFieldState(
                    value = value,
                    onValueChange = { value = it },
                )
        }
        composeRule.waitForIdle()

        assertEquals("abc", state.text.toString())
        assertEquals(TextRange(3, 3), state.selection)

        composeRule.runOnIdle {
            value = TextFieldValue("xy", TextRange(1, 99))
        }
        composeRule.waitForIdle()

        assertEquals("xy", state.text.toString())
        assertEquals(TextRange(1, 2), state.selection)
    }

    @Test
    fun textFieldValueOverload_localEditAndSelectionChange_forwardsToOnValueChange() {
        var value by mutableStateOf(TextFieldValue("hello", TextRange(5)))
        lateinit var state: TextFieldState

        composeRule.setContent {
            state =
                rememberSyncedTextFieldState(
                    value = value,
                    onValueChange = { value = it },
                )
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            state.edit {
                append("!")
                selection = TextRange(0, 6)
            }
        }
        composeRule.waitForIdle()

        assertEquals(TextFieldValue("hello!", TextRange(0, 6)), value)
    }
}
