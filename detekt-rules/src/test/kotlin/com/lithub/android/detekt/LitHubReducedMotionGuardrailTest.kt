package com.lithub.android.detekt

import io.github.detekt.test.utils.compileContentForTest
import io.gitlab.arturbosch.detekt.test.lint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubReducedMotionGuardrailTest {
    private val rule = LitHubReducedMotionGuardrail()

    @Test
    fun flagsBareAnimatedVisibility() {
        val code =
            """
            package com.lithub.android.feature.repo

            import androidx.compose.animation.AnimatedVisibility

            fun BadSuggestionPopup(visible: Boolean) {
                AnimatedVisibility(visible = visible) {
                }
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("LitHubAnimatedVisibility"))
    }

    @Test
    fun flagsAnimatedVisibilityMissingExitTransition() {
        val code =
            """
            package com.lithub.android.feature.repo

            import androidx.compose.animation.AnimatedVisibility
            import com.lithub.android.core.designsystem.theme.LitHubMotion

            fun PartialVisibility(visible: Boolean) {
                AnimatedVisibility(
                    visible = visible,
                    enter = LitHubMotion.expandEnter(),
                ) {
                }
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("LitHubAnimatedVisibility"))
    }

    @Test
    fun allowsAnimatedVisibilityWithExplicitEnterAndExit() {
        val code =
            """
            package com.lithub.android.feature.repo

            import androidx.compose.animation.AnimatedVisibility
            import com.lithub.android.core.designsystem.theme.LitHubMotion

            fun ExplicitVisibility(visible: Boolean) {
                AnimatedVisibility(
                    visible = visible,
                    enter = LitHubMotion.expandEnter(),
                    exit = LitHubMotion.collapseExit(),
                ) {
                }
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun flagsUnwrappedSpringCalls() {
        val code =
            """
            package com.lithub.android.feature.pr

            import androidx.compose.animation.core.Spring
            import androidx.compose.animation.core.spring

            fun BadZoom() {
                val spec = spring<Float>(stiffness = Spring.StiffnessMediumLow)
                val qualified = androidx.compose.animation.core.spring<Float>()
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(2, findings.size)
        assertTrue(findings.all { it.message.contains("LitHubMotion.specOrSnap") })
    }

    @Test
    fun allowsSpringWrappedInSpecOrSnap() {
        val code =
            """
            package com.lithub.android.feature.inbox

            import androidx.compose.animation.core.Spring
            import androidx.compose.animation.core.spring
            import com.lithub.android.core.designsystem.theme.LitHubMotion

            fun GoodMotion(isDragging: Boolean) {
                val direct = LitHubMotion.specOrSnap(spring<Float>(stiffness = Spring.StiffnessMediumLow))
                val branched =
                    LitHubMotion.specOrSnap(
                        if (isDragging) {
                            spring(dampingRatio = 0.78f, stiffness = 2200f)
                        } else {
                            LitHubMotion.FastFloatSpatialSpec
                        },
                    )
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun flagsDirectAnimateScrollCalls() {
        val code =
            """
            package com.lithub.android.feature.repo

            suspend fun BadScroll(
                listState: Any,
                scrollState: Any,
            ) {
                listState.animateScrollToItem(3)
                scrollState.animateScrollTo(100)
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(2, findings.size)
        assertTrue(findings.any { it.message.contains("scrollToItemRespectingMotion") })
        assertTrue(findings.any { it.message.contains("scrollToRespectingMotion") })
    }

    @Test
    fun flagsRawAnimateItemCalls() {
        val code =
            """
            package com.lithub.android.feature.search

            fun BadListItem(modifier: Any) {
                modifier.animateItem()
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("litHubAnimateItem"))
    }

    @Test
    fun flagsRawLinearWavyProgressIndicatorCalls() {
        val code =
            """
            package com.lithub.android.auth

            fun BadSignInProgress() {
                LinearWavyProgressIndicator()
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertEquals(1, findings.size)
        assertTrue(findings.single().message.contains("LitHubWavyProgressIndicator"))
    }

    @Test
    fun excludesLitHubMotionFile() {
        val code =
            """
            package com.lithub.android.core.designsystem.theme

            import androidx.compose.animation.AnimatedVisibility
            import androidx.compose.animation.core.spring

            val InternalSpec = spring<Float>()

            suspend fun Helper(listState: Any, modifier: Any) {
                AnimatedVisibility(visible = true) {}
                listState.animateScrollToItem(0)
                modifier.animateItem()
            }
            """.trimIndent()

        val ktFile = compileContentForTest(code, "LitHubMotion.kt")
        val findings = rule.lint(ktFile)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun excludesLitHubWavyProgressIndicatorFile() {
        val code =
            """
            package com.lithub.android.core.designsystem.component

            fun LitHubWavyProgressIndicator() {
                LinearWavyProgressIndicator()
            }
            """.trimIndent()

        val ktFile = compileContentForTest(code, "LitHubWavyProgressIndicator.kt")
        val findings = rule.lint(ktFile)
        assertTrue(findings.isEmpty())
    }

    @Test
    fun respectsLocalSuppressAnnotation() {
        val code =
            """
            package com.lithub.android.core.designsystem.component

            import androidx.compose.animation.AnimatedVisibility
            import androidx.compose.animation.core.spring

            @Suppress("LitHubReducedMotionGuardrail")
            private val IntentionalSpec = spring<Float>()

            @Suppress("LitHubReducedMotionGuardrail")
            suspend fun IntentionalCalls(listState: Any, modifier: Any) {
                AnimatedVisibility(visible = true) {}
                listState.animateScrollToItem(0)
                modifier.animateItem()
                LinearWavyProgressIndicator()
            }
            """.trimIndent()

        val findings = rule.lint(code)
        assertTrue(findings.isEmpty())
    }
}
