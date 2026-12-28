package com.lithub.android.detekt

import io.gitlab.arturbosch.detekt.test.lint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HardcodedWhiteOnSemanticAccentTest {
    private val rule = HardcodedWhiteOnSemanticAccent()

    @Test
    fun flagsWhiteIconTintOnDirectAndAliasedPrimaryBackground() {
        val code =
            """
            package com.lithub.android.core.designsystem.component

            import androidx.compose.foundation.background
            import androidx.compose.foundation.layout.Box
            import androidx.compose.material3.Icon
            import androidx.compose.material3.MaterialTheme
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.graphics.Color

            fun CheckedTaskBox(checked: Boolean) {
                val accentColor = MaterialTheme.colorScheme.primary
                Box(
                    modifier = Modifier.then(if (checked) Modifier.background(accentColor) else Modifier),
                ) {
                    Icon(imageVector = Unit, contentDescription = null, tint = Color.White)
                }
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("MaterialTheme.colorScheme.onPrimary"))
    }

    @Test
    fun flagsWhiteTextColorOnCoralAndErrorSurfaces() {
        val code =
            """
            package com.lithub.android.app

            import androidx.compose.foundation.background
            import androidx.compose.foundation.layout.Box
            import androidx.compose.material3.MaterialTheme
            import androidx.compose.material3.Surface
            import androidx.compose.material3.Text
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.graphics.Color

            fun UnreadBadges(extended: Any) {
                Box(modifier = Modifier.background(extended.coral)) {
                    Text(text = "12", color = Color.White)
                }
                Surface(color = extended.coral) {
                    Text(text = "12", color = Color.White)
                }
                Surface(color = MaterialTheme.colorScheme.error) {
                    Text(text = "ERR", color = Color.White)
                }
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(3, findings.size)
        assertTrue(findings.all { it.message.contains("MaterialTheme.colorScheme.onError") })
    }

    @Test
    fun flagsWhiteTextColorOnTertiaryBackground() {
        val code =
            """
            package com.lithub.android.feature.pr

            import androidx.compose.material3.MaterialTheme
            import androidx.compose.material3.Surface
            import androidx.compose.material3.Text
            import androidx.compose.ui.graphics.Color

            fun MergedBadge() {
                Surface(color = MaterialTheme.colorScheme.tertiary) {
                    Text(text = "Merged", color = Color.White)
                }
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("MaterialTheme.colorScheme.onTertiary"))
    }

    @Test
    fun allowsSemanticOnColorsAndDarkMediaOverlays() {
        val code =
            """
            package com.lithub.android.core.designsystem.component

            import androidx.compose.foundation.background
            import androidx.compose.foundation.layout.Box
            import androidx.compose.material3.Icon
            import androidx.compose.material3.MaterialTheme
            import androidx.compose.material3.Surface
            import androidx.compose.material3.Text
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.graphics.Color

            fun CompliantComponents(extended: Any) {
                Box(modifier = Modifier.background(MaterialTheme.colorScheme.primary)) {
                    Icon(imageVector = Unit, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                }
                Surface(color = extended.coral) {
                    Text(text = "12", color = MaterialTheme.colorScheme.onError)
                }
                Surface(color = Color.Black.copy(alpha = 0.68f)) {
                    Text(text = "100%", color = Color.White)
                    Icon(imageVector = Unit, contentDescription = null, tint = Color.White)
                }
                Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(text = "Active", color = Color.White.copy(alpha = 0.72f))
                }
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun respectsSuppressAnnotation() {
        val code =
            """
            package com.lithub.android.feature.repo

            import androidx.compose.material3.MaterialTheme
            import androidx.compose.material3.Surface
            import androidx.compose.material3.Text
            import androidx.compose.ui.graphics.Color

            fun SuppressedBadge() {
                Surface(color = MaterialTheme.colorScheme.primary) {
                    @Suppress("HardcodedWhiteOnSemanticAccent")
                    Text(text = "Overlay", color = Color.White)
                }
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }
}
