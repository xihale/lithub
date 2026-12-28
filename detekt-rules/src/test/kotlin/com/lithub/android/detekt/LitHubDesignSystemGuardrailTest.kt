package com.lithub.android.detekt

import io.gitlab.arturbosch.detekt.test.lint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubDesignSystemGuardrailTest {
    private val rule = LitHubDesignSystemGuardrail()

    @Test
    fun flagsLitHubTopAppBarWithStatusBarsPaddingAndZeroWindowInsets() {
        val code =
            """
            package com.lithub.android.feature.repo

            import androidx.compose.foundation.layout.WindowInsets
            import androidx.compose.foundation.layout.statusBarsPadding
            import androidx.compose.ui.Modifier
            import com.lithub.android.core.designsystem.component.LitHubTopAppBar

            fun BadTopBar() {
                LitHubTopAppBar(
                    modifier = Modifier.statusBarsPadding(),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = {},
                )
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("statusBarsPadding"))
        assertTrue(findings.single().message.contains("WindowInsets"))
    }

    @Test
    fun flagsLitHubTopAppBarWithStatusBarsPaddingOnly() {
        val code =
            """
            package com.lithub.android.feature.repo

            import androidx.compose.foundation.layout.statusBarsPadding
            import androidx.compose.ui.Modifier
            import com.lithub.android.core.designsystem.component.LitHubTopAppBar

            fun BadTopBar() {
                LitHubTopAppBar(
                    modifier = Modifier.statusBarsPadding(),
                    title = {},
                )
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("statusBarsPadding"))
    }

    @Test
    fun flagsLitHubTopAppBarWithZeroWindowInsetsOnly() {
        val code =
            """
            package com.lithub.android.feature.repo

            import androidx.compose.foundation.layout.WindowInsets
            import androidx.compose.ui.unit.dp
            import com.lithub.android.core.designsystem.component.LitHubTopAppBar

            fun BadTopBar() {
                LitHubTopAppBar(
                    windowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
                    title = {},
                )
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("zero WindowInsets"))
    }

    @Test
    fun allowsLitHubTopAppBarWithDefaultWindowInsets() {
        val code =
            """
            package com.lithub.android.feature.repo

            import com.lithub.android.core.designsystem.component.LitHubTopAppBar
            import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets

            fun GoodTopBars() {
                LitHubTopAppBar(title = {})
                LitHubTopAppBar(
                    windowInsets = defaultLitHubTopAppBarWindowInsets(),
                    title = {},
                )
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun allowsStatusBarsPaddingOnNonTopAppBarOverlay() {
        val code =
            """
            package com.lithub.android.core.designsystem.component

            import androidx.compose.foundation.layout.Box
            import androidx.compose.foundation.layout.statusBarsPadding
            import androidx.compose.ui.Modifier

            fun ImageViewerOverlay() {
                Box(modifier = Modifier.statusBarsPadding()) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun flagsFullyQualifiedRawPrimitiveCallsOutsideDesignSystem() {
        val code =
            """
            package com.lithub.android.feature.inbox

            fun BypassScreen() {
                androidx.compose.material3.OutlinedTextField(value = "", onValueChange = {})
                androidx.compose.material3.DropdownMenu(expanded = false, onDismissRequest = {}) {}
                androidx.compose.material3.DropdownMenuItem(text = {}, onClick = {})
                androidx.compose.material3.TopAppBar(title = {})
                androidx.compose.material3.ModalBottomSheet(onDismissRequest = {}) {}
                androidx.activity.compose.BackHandler(enabled = true) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(6, findings.size)
        assertTrue(findings.any { it.message.contains("LitHubOutlinedTextField") })
        assertTrue(findings.any { it.message.contains("LitHubDropdownMenu") })
        assertTrue(findings.any { it.message.contains("LitHubDropdownMenuItem") })
        assertTrue(findings.any { it.message.contains("LitHubTopAppBar") })
        assertTrue(findings.any { it.message.contains("LitHubModalBottomSheet") })
        assertTrue(findings.any { it.message.contains("LitHubPredictiveBackContainer") })
    }

    @Test
    fun allowsFullyQualifiedRawPrimitiveCallsInsideDesignSystem() {
        val code =
            """
            package com.lithub.android.core.designsystem.component

            fun DesignSystemWrapper() {
                androidx.compose.material3.OutlinedTextField(value = "", onValueChange = {})
                androidx.activity.compose.BackHandler(enabled = true) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun respectsLocalSuppressAnnotation() {
        val code =
            """
            package com.lithub.android.feature.today

            import androidx.compose.foundation.layout.WindowInsets
            import com.lithub.android.core.designsystem.component.LitHubTopAppBar

            fun NestedTopBar() {
                @Suppress("LitHubDesignSystemGuardrail")
                LitHubTopAppBar(
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = {},
                )
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }
}
