package com.lithub.android.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty

/**
 * Enforces DESIGN.md reduced-motion guardrails via AST analysis outside `LitHubMotion.kt` and
 * `LitHubWavyProgressIndicator.kt`.
 *
 * Flags:
 * 1. Bare `AnimatedVisibility(...)` calls that omit `enter` or `exit` transitions instead of using
 *    `LitHubAnimatedVisibility` or explicit `LitHubMotion` transitions.
 * 2. Unwrapped `spring(...)` calls not enclosed in `LitHubMotion.specOrSnap(...)`.
 * 3. Direct `animateScrollToItem(...)` and `animateScrollTo(...)` calls instead of
 *    `scrollToItemRespectingMotion(...)` and `scrollToRespectingMotion(...)`.
 * 4. Raw `animateItem(...)` calls instead of `litHubAnimateItem(...)`.
 * 5. Raw `LinearWavyProgressIndicator(...)` calls instead of `LitHubWavyProgressIndicator(...)`.
 *
 * Intentional exceptions (such as a pre-allocated spring spec whose call site already short-circuits
 * on `reducedMotion`) may be suppressed locally with `@Suppress("LitHubReducedMotionGuardrail")`.
 */
class LitHubReducedMotionGuardrail(
    config: Config = Config.empty,
) : Rule(config) {
    override val issue: Issue =
        Issue(
            id = "LitHubReducedMotionGuardrail",
            severity = Severity.Defect,
            description =
                "Respect LitHubTheme.reducedMotion by using LitHubAnimatedVisibility, wrapping spring(...) " +
                    "in LitHubMotion.specOrSnap(...), using scrollToItemRespectingMotion(...) / " +
                    "scrollToRespectingMotion(...) instead of direct animateScrollTo* calls, using " +
                    "litHubAnimateItem(...) instead of raw animateItem(...), and using " +
                    "LitHubWavyProgressIndicator(...) instead of raw LinearWavyProgressIndicator(...). " +
                    "Suppress verified exceptions locally with @Suppress(\"LitHubReducedMotionGuardrail\").",
            debt = Debt.TEN_MINS,
        )

    private var isExcludedFile: Boolean = false

    override fun visitKtFile(file: KtFile) {
        val normalizedPath = file.virtualFilePath.replace('\\', '/')
        val fileName = normalizedPath.substringAfterLast('/').ifEmpty { file.name }
        isExcludedFile =
            fileName == LIT_HUB_MOTION_FILE ||
            fileName == LIT_HUB_WAVY_PROGRESS_FILE ||
            normalizedPath.contains("/src/test/") ||
            normalizedPath.contains("/src/androidTest/")
        if (isExcludedFile) return
        super.visitKtFile(file)
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        if (isExcludedFile) return

        when (expression.calleeExpression?.text) {
            ANIMATED_VISIBILITY_NAME -> inspectAnimatedVisibilityCall(expression)
            SPRING_NAME -> inspectSpringCall(expression)
            ANIMATE_SCROLL_TO_ITEM_NAME ->
                reportDirectCall(
                    expression = expression,
                    message =
                        "Direct animateScrollToItem(...) bypasses LitHubTheme.reducedMotion. " +
                            "Use scrollToItemRespectingMotion(..., reducedMotion) from LitHubMotion instead.",
                )
            ANIMATE_SCROLL_TO_NAME ->
                reportDirectCall(
                    expression = expression,
                    message =
                        "Direct animateScrollTo(...) bypasses LitHubTheme.reducedMotion. " +
                            "Use scrollToRespectingMotion(..., reducedMotion) from LitHubMotion instead.",
                )
            ANIMATE_ITEM_NAME ->
                reportDirectCall(
                    expression = expression,
                    message =
                        "Direct animateItem(...) bypasses LitHubTheme.reducedMotion. " +
                            "Use litHubAnimateItem(...) from LitHubMotion instead.",
                )
            LINEAR_WAVY_PROGRESS_INDICATOR_NAME ->
                reportDirectCall(
                    expression = expression,
                    message =
                        "Direct LinearWavyProgressIndicator(...) bypasses LitHubTheme.reducedMotion. " +
                            "Use LitHubWavyProgressIndicator(...) from :core:designsystem instead.",
                )
        }
    }

    private fun reportDirectCall(
        expression: KtCallExpression,
        message: String,
    ) {
        report(
            CodeSmell(
                issue = issue,
                entity = Entity.from(expression),
                message = message,
            ),
        )
    }

    private fun inspectAnimatedVisibilityCall(expression: KtCallExpression) {
        val nonLambdaArgs = expression.valueArguments.filter { it !is KtLambdaArgument }
        val namedArgs = nonLambdaArgs.mapNotNull { it.getArgumentName()?.asName?.asString() }.toSet()
        val hasNamedEnterAndExit = "enter" in namedArgs && "exit" in namedArgs
        val positionalCount = nonLambdaArgs.count { it.getArgumentName() == null }
        val hasPositionalEnterAndExit = positionalCount >= POSITIONAL_ARGS_WITH_ENTER_AND_EXIT

        if (hasNamedEnterAndExit || hasPositionalEnterAndExit) return

        report(
            CodeSmell(
                issue = issue,
                entity = Entity.from(expression),
                message =
                    "Bare AnimatedVisibility(...) omits enter/exit transitions and bypasses " +
                        "LitHubTheme.reducedMotion. Use LitHubAnimatedVisibility(...) from LitHubMotion " +
                        "or pass explicit LitHubMotion enter and exit transitions.",
            ),
        )
    }

    private fun inspectSpringCall(expression: KtCallExpression) {
        if (isInsideSpecOrSnapCall(expression)) return

        report(
            CodeSmell(
                issue = issue,
                entity = Entity.from(expression),
                message =
                    "Unwrapped spring(...) bypasses LitHubTheme.reducedMotion. Wrap it in " +
                        "LitHubMotion.specOrSnap(...) or use LitHubMotion.spatialSpec(...).",
            ),
        )
    }

    private fun isInsideSpecOrSnapCall(expression: KtCallExpression): Boolean {
        var current: PsiElement? = expression.parent
        var found = false
        while (current != null && !found && !isScopeBoundary(current)) {
            if (current is KtCallExpression && current.calleeExpression?.text == SPEC_OR_SNAP_NAME) {
                found = true
            }
            current = current.parent
        }
        return found
    }

    private fun isScopeBoundary(element: PsiElement): Boolean =
        element is KtNamedFunction || element is KtProperty || element is KtFile

    private companion object {
        const val LIT_HUB_MOTION_FILE = "LitHubMotion.kt"
        const val LIT_HUB_WAVY_PROGRESS_FILE = "LitHubWavyProgressIndicator.kt"
        const val ANIMATED_VISIBILITY_NAME = "AnimatedVisibility"
        const val SPRING_NAME = "spring"
        const val SPEC_OR_SNAP_NAME = "specOrSnap"
        const val ANIMATE_SCROLL_TO_ITEM_NAME = "animateScrollToItem"
        const val ANIMATE_SCROLL_TO_NAME = "animateScrollTo"
        const val ANIMATE_ITEM_NAME = "animateItem"
        const val LINEAR_WAVY_PROGRESS_INDICATOR_NAME = "LinearWavyProgressIndicator"
        const val POSITIONAL_ARGS_WITH_ENTER_AND_EXIT = 4
    }
}
