package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextRange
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
}
