package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeFontSizeSp
import com.lithub.android.core.designsystem.theme.LocalCodeWordWrapDefault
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
class CodeReadingSettingsPropagationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun litHubTheme_clampsCodeFontSizeAndPropagatesCodeLocals() {
        var fontSizeState by mutableIntStateOf(6)
        var wrapState by mutableStateOf(true)
        var observedFontSize = -1
        var observedWrap = false
        var observedStyle: TextStyle? = null

        composeRule.setContent {
            LitHubTheme(
                codeFontSizeSp = fontSizeState,
                codeWordWrapDefault = wrapState,
            ) {
                observedFontSize = LocalCodeFontSizeSp.current
                observedWrap = LocalCodeWordWrapDefault.current
                observedStyle = LitHubTheme.codeTextStyle
            }
        }

        composeRule.runOnIdle {
            assertEquals(11, observedFontSize)
            assertTrue(observedWrap)
            assertEquals(11.sp, observedStyle?.fontSize)
            assertEquals(16.sp, observedStyle?.lineHeight)
        }

        fontSizeState = 30
        wrapState = false
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(18, observedFontSize)
            assertFalse(observedWrap)
            assertEquals(18.sp, observedStyle?.fontSize)
            assertEquals(23.sp, observedStyle?.lineHeight)
        }
    }

    @Test
    fun rememberCodeGutterWidthDp_remeasuresDynamicallyBetween11SpAnd18Sp() {
        var fontSizeState by mutableIntStateOf(11)
        var measuredGutterWidth: Dp = 0.dp

        composeRule.setContent {
            LitHubTheme(codeFontSizeSp = fontSizeState) {
                measuredGutterWidth =
                    rememberCodeGutterWidthDp(
                        lineCount = 1_200,
                        horizontalPadding = 20.dp,
                    )
            }
        }

        var gutterAt11Sp = 0.dp
        composeRule.runOnIdle {
            gutterAt11Sp = measuredGutterWidth
            assertTrue("Expected gutter width > 20.dp at 11.sp, got $gutterAt11Sp", gutterAt11Sp > 20.dp)
        }

        fontSizeState = 18
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertTrue(
                "Expected gutter width at 18.sp ($measuredGutterWidth) to exceed 11.sp ($gutterAt11Sp)",
                measuredGutterWidth > gutterAt11Sp,
            )
        }
    }

    @Test
    fun litHubFreePanCodeSurface_usesThemeCodeFontSizeAndWordWrapDefault() {
        var fontSizeState by mutableIntStateOf(11)
        var wrapState by mutableStateOf(true)

        composeRule.setContent {
            LitHubTheme(
                codeFontSizeSp = fontSizeState,
                codeWordWrapDefault = wrapState,
            ) {
                LitHubFreePanCodeSurface(
                    lines =
                        listOf(
                            AnnotatedString("fun greet(name: String) = \"Hello, \$name!\""),
                            AnnotatedString("println(greet(\"LitHub\"))"),
                        ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("println(greet(\"LitHub\"))").assertIsDisplayed()

        fontSizeState = 18
        wrapState = false
        composeRule.waitForIdle()

        composeRule.onNodeWithText("println(greet(\"LitHub\"))").assertIsDisplayed()
    }
}
