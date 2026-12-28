package com.lithub.android.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtValueArgument

/**
 * Enforces DESIGN.md §4.1: structural surfaces, controls, badges, and inline banners use 0dp
 * Crisp Paper geometry (`LitHubCardShape`, `LitHubCodeShape`, `LitHubControlShape`, or
 * `RectangleShape`), reserving circular/pill geometry for `CircleShape`, `LitHubPillShape`,
 * or `RoundedCornerShape(percent = 50)`.
 *
 * Flags `RoundedCornerShape(...)` calls with non-zero arguments outside allowlisted zero-dp
 * and 50% circular/pill forms.
 *
 * Intentional exceptions (such as home-screen widget previews, predictive back animations, or
 * decorative quote bars) may be suppressed locally with
 * `@Suppress("NonZeroStructuralCornerRadius")`.
 */
class NonZeroStructuralCornerRadius(
    config: Config = Config.empty,
) : Rule(config) {
    override val issue: Issue =
        Issue(
            id = "NonZeroStructuralCornerRadius",
            severity = Severity.Defect,
            description =
                "Structural Compose surfaces must use 0dp corners per DESIGN.md §4.1 " +
                    "(LitHubCardShape, LitHubCodeShape, LitHubControlShape, or RectangleShape). " +
                    "Use CircleShape or RoundedCornerShape(percent = 50) for circular/pill indicators, " +
                    "or suppress documented exceptions with @Suppress(\"NonZeroStructuralCornerRadius\").",
            debt = Debt.TEN_MINS,
        )

    private var isComposeUiFile: Boolean = false

    override fun visitKtFile(file: KtFile) {
        isComposeUiFile =
            file.importDirectives.any { directive ->
                directive.importPath?.pathStr?.startsWith(COMPOSE_IMPORT_PREFIX) == true
            }
        if (!isComposeUiFile) return
        super.visitKtFile(file)
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        if (!isComposeUiFile || expression.calleeExpression?.text != ROUNDED_CORNER_SHAPE_NAME) return

        val args = expression.valueArguments
        if (args.isNotEmpty() && !isZeroRadiusCall(args) && !isFullPillPercentCall(args)) {
            report(
                CodeSmell(
                    issue = issue,
                    entity = Entity.from(expression),
                    message =
                        "Non-zero ${expression.text.replace(WHITESPACE_REGEX, " ")} violates DESIGN.md §4.1 " +
                            "0dp structural geometry. Use LitHubControlShape, LitHubCardShape, LitHubCodeShape, " +
                            "or RectangleShape (or CircleShape / RoundedCornerShape(percent = 50) for pills), " +
                            "or suppress documented exceptions with @Suppress(\"NonZeroStructuralCornerRadius\").",
                ),
            )
        }
    }

    private fun isZeroRadiusCall(args: List<KtValueArgument>): Boolean =
        args.all { arg -> isZeroLiteral(arg.getArgumentExpression()) }

    private fun isZeroLiteral(expression: KtExpression?): Boolean {
        val normalized = expression?.text?.filterNot(Char::isWhitespace) ?: return false
        return normalized in ZERO_RADIUS_LITERALS
    }

    private fun isFullPillPercentCall(args: List<KtValueArgument>): Boolean {
        if (args.size == 1) {
            val arg = args.single()
            val argName = arg.getArgumentName()?.asName?.asString()
            val value = arg.getArgumentExpression()?.text?.filterNot(Char::isWhitespace)
            if (value == FULL_PILL_PERCENT && (argName == null || argName == "percent")) {
                return true
            }
        }
        return args.all { arg ->
            val argName = arg.getArgumentName()?.asName?.asString()
            val value = arg.getArgumentExpression()?.text?.filterNot(Char::isWhitespace)
            argName in PERCENT_CORNER_PARAM_NAMES && value == FULL_PILL_PERCENT
        }
    }

    private companion object {
        const val COMPOSE_IMPORT_PREFIX = "androidx.compose."
        const val ROUNDED_CORNER_SHAPE_NAME = "RoundedCornerShape"
        const val FULL_PILL_PERCENT = "50"

        val ZERO_RADIUS_LITERALS = setOf("0", "0.dp", "0f", "0.0.dp", "0.0f")
        val PERCENT_CORNER_PARAM_NAMES =
            setOf("topStartPercent", "topEndPercent", "bottomEndPercent", "bottomStartPercent")
        val WHITESPACE_REGEX = Regex("""\s+""")
    }
}
