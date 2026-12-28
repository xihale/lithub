package com.lithub.android.core.designsystem.component

import android.app.Application
import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.lithub.android.core.designsystem.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class UiTextTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    @Test
    fun resolve_handlesDynamicStringResourcePluralAndNestedUiText() {
        assertEquals("hello", UiText.DynamicString("hello").resolve(context))
        assertEquals(
            context.getString(R.string.designsystem_error_no_internet),
            UiText.StringResource(R.string.designsystem_error_no_internet).resolve(context),
        )
        assertEquals(
            context.getString(R.string.designsystem_clipboard_copied_value, "https://github.com"),
            UiText.StringResource(R.string.designsystem_clipboard_copied_value, "https://github.com").resolve(context),
        )
        val nested =
            UiText.StringResource(
                R.string.designsystem_clipboard_copied_value,
                UiText.StringResource(R.string.designsystem_error_no_internet),
            )
        assertEquals(
            context.getString(
                R.string.designsystem_clipboard_copied_value,
                context.getString(R.string.designsystem_error_no_internet),
            ),
            nested.resolve(context),
        )
        assertEquals(
            context.resources.getQuantityString(R.plurals.designsystem_offline_sync_pending, 1, 1),
            UiText.PluralResource(R.plurals.designsystem_offline_sync_pending, 1).resolve(context),
        )
        assertEquals(
            context.resources.getQuantityString(R.plurals.designsystem_offline_sync_pending, 3, 3),
            UiText.PluralResource(R.plurals.designsystem_offline_sync_pending, 3).resolve(context),
        )
    }

    @Test
    fun asString_resolvesVariantsInCompose() {
        val label = UiText.StringResource(R.string.designsystem_clipboard_copied_value, "branch")
        val plural = UiText.PluralResource(R.plurals.designsystem_offline_sync_pending, 2)
        composeRule.setContent {
            Text(text = label.asString())
            Text(text = plural.asString())
        }

        composeRule.onNodeWithText("Copied branch").assertIsDisplayed()
        composeRule
            .onNodeWithText(context.resources.getQuantityString(R.plurals.designsystem_offline_sync_pending, 2, 2))
            .assertIsDisplayed()
    }
}
