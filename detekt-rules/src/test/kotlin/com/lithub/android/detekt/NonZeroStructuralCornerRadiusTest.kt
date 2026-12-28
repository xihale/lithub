package com.lithub.android.detekt

import io.gitlab.arturbosch.detekt.test.lint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NonZeroStructuralCornerRadiusTest {
    private val rule = NonZeroStructuralCornerRadius()

    @Test
    fun flagsNonZeroDpAndDynamicRoundedCornerShapes() {
        val code =
            """
            package com.lithub.android.feature.inbox

            import androidx.compose.foundation.shape.RoundedCornerShape
            import androidx.compose.material3.Surface
            import androidx.compose.ui.unit.dp

            fun DriftedSurfaces(radius: Float) {
                Surface(shape = RoundedCornerShape(4.dp)) {}
                Surface(shape = RoundedCornerShape(8.dp)) {}
                Surface(shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)) {}
                Surface(shape = RoundedCornerShape(999.dp)) {}
                Surface(shape = RoundedCornerShape(radius)) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(5, findings.size)
        assertTrue(findings.all { it.message.contains("LitHubControlShape") })
    }

    @Test
    fun allowsZeroDpAndCircularOrPillShapes() {
        val code =
            """
            package com.lithub.android.feature.inbox

            import androidx.compose.foundation.shape.CircleShape
            import androidx.compose.foundation.shape.RoundedCornerShape
            import androidx.compose.material3.Surface
            import androidx.compose.ui.graphics.RectangleShape
            import androidx.compose.ui.unit.dp

            fun CompliantShapes() {
                Surface(shape = RoundedCornerShape(0.dp)) {}
                Surface(shape = RoundedCornerShape(topStart = 0.dp, bottomEnd = 0.dp)) {}
                Surface(shape = RoundedCornerShape(percent = 50)) {}
                Surface(shape = RoundedCornerShape(50)) {}
                Surface(
                    shape = RoundedCornerShape(
                        topStartPercent = 50,
                        topEndPercent = 50,
                        bottomEndPercent = 50,
                        bottomStartPercent = 50,
                    ),
                ) {}
                Surface(shape = CircleShape) {}
                Surface(shape = RectangleShape) {}
                Surface(shape = LitHubPillShape) {}
                Surface(shape = LitHubControlShape) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun respectsSuppressAnnotationsOnPropertyAndExpression() {
        val code =
            """
            package com.lithub.android.widget

            import androidx.compose.foundation.shape.RoundedCornerShape
            import androidx.compose.material3.Surface
            import androidx.compose.ui.unit.dp

            @Suppress("NonZeroStructuralCornerRadius")
            private val WidgetPreviewShape = RoundedCornerShape(24.dp)

            fun SuppressedWidgetPreview() {
                Surface(
                    shape =
                        @Suppress("NonZeroStructuralCornerRadius")
                        RoundedCornerShape(24.dp),
                ) {}
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }
}
