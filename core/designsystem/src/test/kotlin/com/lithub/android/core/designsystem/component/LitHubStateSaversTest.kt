package com.lithub.android.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubStateSaversTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun stringListSaver_restoresOrderedValuesAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var updateList: ((List<String>) -> Unit)? = null
        var observed: List<String> = emptyList()

        restorationTester.setContent {
            var items by rememberSaveable(stateSaver = StringListSaver) { mutableStateOf(emptyList()) }
            updateList = { items = it }
            observed = items
            Text(items.joinToString(","))
        }

        val expected = listOf("xihale/lithub", "android/compose", "")
        composeRule.runOnIdle { updateList?.invoke(expected) }
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        assertEquals(expected, observed)
        composeRule.onNodeWithText("xihale/lithub,android/compose,").assertIsDisplayed()
    }

    @Test
    fun stringMapSaver_restoresKeyValuePairsAndOrderAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var updateMap: ((Map<String, String>) -> Unit)? = null
        var observed: Map<String, String> = emptyMap()

        restorationTester.setContent {
            var values by rememberSaveable(stateSaver = StringMapSaver) { mutableStateOf(emptyMap()) }
            updateMap = { values = it }
            observed = values
            Text(values.entries.joinToString("|") { "${it.key}=${it.value}" })
        }

        val expected =
            linkedMapOf(
                "env" to "production",
                "tag" to "v2.1.0=rc1,final",
                "empty" to "",
            )
        composeRule.runOnIdle { updateMap?.invoke(expected) }
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        assertEquals(expected, observed)
        assertEquals(expected.keys.toList(), observed.keys.toList())
        composeRule.onNodeWithText("env=production|tag=v2.1.0=rc1,final|empty=").assertIsDisplayed()
    }
}
