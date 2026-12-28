package com.lithub.android.detekt

import io.gitlab.arturbosch.detekt.test.lint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Sub48dpClickableControlTest {
    private val rule = Sub48dpClickableControl()

    @Test
    fun flagsFixedSub48dpHeightOnClickableModifier() {
        val code =
            """
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.layout.Row
            import androidx.compose.foundation.layout.height
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            fun CompactButton(onClick: () -> Unit) {
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .clickable(onClick = onClick),
                ) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains(".height(36.dp)"))
    }

    @Test
    fun flagsSub48dpDefaultMinSizeOnClickableModifier() {
        val code =
            """
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.layout.Row
            import androidx.compose.foundation.layout.defaultMinSize
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            fun CompactToggle(onClick: () -> Unit) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable(onClick = onClick),
                ) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("minHeight = 40.dp"))
    }

    @Test
    fun flagsSub48dpClickableSurface() {
        val code =
            """
            import androidx.compose.foundation.layout.height
            import androidx.compose.material3.Surface
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            fun RetryPill(onRetry: () -> Unit) {
                Surface(
                    onClick = onRetry,
                    modifier = Modifier.height(28.dp),
                ) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains(".height(28.dp)"))
    }

    @Test
    fun allowsLitHubTouchTargetWithCompactVisualSurfaceInside() {
        val code =
            """
            import androidx.compose.foundation.layout.height
            import androidx.compose.material3.Surface
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            fun RetryPill(onRetry: () -> Unit) {
                LitHubTouchTarget(onClick = onRetry) {
                    Surface(
                        modifier = Modifier.height(28.dp),
                    ) {}
                }
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun allowsLitHubMinTouchTargetAndFullWidthListRows() {
        val code =
            """
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.layout.Row
            import androidx.compose.foundation.layout.fillMaxWidth
            import androidx.compose.foundation.layout.height
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            fun CompliantRows(onClick: () -> Unit) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .litHubMinTouchTarget()
                        .clickable(onClick = onClick),
                ) {}
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onClick),
                ) {}
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(onClick = onClick),
                ) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun honorsExplicitSuppressionAnnotation() {
        val code =
            """
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.layout.Row
            import androidx.compose.foundation.layout.height
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            @Suppress("Sub48dpClickableControl")
            fun IntentionalCompactControl(onClick: () -> Unit) {
                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .clickable(onClick = onClick),
                ) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun flagsSub48dpHeightInNamedAndPositional() {
        val code =
            """
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.layout.Row
            import androidx.compose.foundation.layout.heightIn
            import androidx.compose.foundation.selection.toggleable
            import androidx.compose.material3.Surface
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            fun CompactControls(onClick: () -> Unit) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .toggleable(value = true, onValueChange = { onClick() }),
                ) {}
                Row(
                    modifier = Modifier
                        .heightIn(40.dp)
                        .clickable(onClick = onClick),
                ) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(2, findings.size)
        assertTrue(findings[0].message.contains(".heightIn(min = 38.dp)"))
        assertTrue(findings[1].message.contains(".heightIn(min = 40.dp)"))
    }

    @Test
    fun flagsSub48dpRequiredHeightInNamedAndPositional() {
        val code =
            """
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.layout.Row
            import androidx.compose.foundation.layout.requiredHeightIn
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            fun CompactRequiredHeightIn(onClick: () -> Unit) {
                Row(
                    modifier = Modifier
                        .requiredHeightIn(min = 40.dp)
                        .clickable(onClick = onClick),
                ) {}
                Row(
                    modifier = Modifier
                        .requiredHeightIn(36.dp)
                        .clickable(onClick = onClick),
                ) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(2, findings.size)
        assertTrue(findings[0].message.contains(".requiredHeightIn(min = 40.dp)"))
        assertTrue(findings[1].message.contains(".requiredHeightIn(min = 36.dp)"))
    }

    @Test
    fun flagsUnsizedCompactClickableRowAndBox() {
        val code =
            """
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.layout.Box
            import androidx.compose.foundation.layout.Row
            import androidx.compose.foundation.layout.padding
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            fun CompactChips(onClick: () -> Unit) {
                Row(
                    modifier = Modifier
                        .clickable(onClick = onClick)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {}
                Box(
                    modifier = Modifier
                        .clickable(onClick = onClick)
                        .padding(4.dp),
                ) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(2, findings.size)
        assertTrue(findings[0].message.contains("Compact clickable Row"))
        assertTrue(findings[1].message.contains("Compact clickable Box"))
    }

    @Test
    fun allowsSufficientHeightInAndFullSizeClickableContainers() {
        val code =
            """
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.layout.Box
            import androidx.compose.foundation.layout.Row
            import androidx.compose.foundation.layout.fillMaxSize
            import androidx.compose.foundation.layout.heightIn
            import androidx.compose.foundation.layout.requiredHeightIn
            import androidx.compose.foundation.layout.sizeIn
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            fun CompliantControls(onClick: () -> Unit) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onClick),
                ) {}
                Row(
                    modifier = Modifier
                        .requiredHeightIn(min = 52.dp)
                        .clickable(onClick = onClick),
                ) {}
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onClick),
                ) {}
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = LitHubMinTouchTargetSize, minHeight = LitHubMinTouchTargetSize)
                        .clickable(onClick = onClick),
                ) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }
}
