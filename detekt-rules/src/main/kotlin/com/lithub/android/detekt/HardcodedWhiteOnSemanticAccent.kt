package com.lithub.android.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtIfExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtValueArgument
import org.jetbrains.kotlin.psi.KtWhenExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.getParentOfType

/**
 * Enforces DESIGN.md §2.2: foreground text/icons over semantic accent backgrounds must use
 * semantic `on*` color tokens (`onPrimary`, `onError`, `onTertiary`) instead of hardcoded
 * `Color.White`, which fails WCAG AA contrast in Dark and AMOLED themes.
 *
 * Flags `Text`, `BasicText`, and `Icon` calls passing `Color.White` for `color` or `tint`
 * inside Compose containers whose `background(...)`, `color`, or `containerColor` references
 * `primary`, `error`, `coral`, or `tertiary` (including single-hop local `val` aliases).
 *
 * Intentional exceptions (such as dark media overlays) may be suppressed locally with
 * `@Suppress("HardcodedWhiteOnSemanticAccent")`.
 */
class HardcodedWhiteOnSemanticAccent(
    config: Config = Config.empty,
) : Rule(config) {
    override val issue: Issue =
        Issue(
            id = "HardcodedWhiteOnSemanticAccent",
            severity = Severity.Defect,
            description =
                "Avoid hardcoded Color.White for text color or icon tint on semantic accent " +
                    "backgrounds (primary, error, coral, tertiary). Use MaterialTheme.colorScheme.onPrimary, " +
                    "onError, or onTertiary instead, or suppress documented exceptions with " +
                    "@Suppress(\"HardcodedWhiteOnSemanticAccent\").",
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
        if (!isComposeUiFile) return

        val calleeName = expression.calleeExpression?.text
        if (calleeName !in FOREGROUND_COMPOSABLE_NAMES || calleeName == null) return

        val colorArgName = if (calleeName == "Icon") "tint" else "color"
        val foregroundArg =
            expression.valueArguments
                .firstOrNull { it.getArgumentName()?.asName?.asString() == colorArgName }
                ?.getArgumentExpression()

        if (foregroundArg != null && containsDirectColorWhite(foregroundArg)) {
            val enclosingFunction = expression.getParentOfType<KtNamedFunction>(strict = true)
            val localVals = collectLocalValInitializers(enclosingFunction)
            val accentToken = findEnclosingSemanticAccent(expression, localVals)
            if (accentToken != null) {
                reportAccentViolation(expression, calleeName, colorArgName, accentToken)
            }
        }
    }

    private fun reportAccentViolation(
        expression: KtCallExpression,
        calleeName: String,
        colorArgName: String,
        accentToken: String,
    ) {
        val recommendedToken =
            when (accentToken) {
                "primary" -> "MaterialTheme.colorScheme.onPrimary"
                "tertiary" -> "MaterialTheme.colorScheme.onTertiary"
                else -> "MaterialTheme.colorScheme.onError"
            }
        report(
            CodeSmell(
                issue = issue,
                entity = Entity.from(expression),
                message =
                    "Hardcoded Color.White used for $calleeName $colorArgName over semantic accent " +
                        "'$accentToken'. Use $recommendedToken so Dark and AMOLED themes meet WCAG AA contrast " +
                        "(or suppress documented exceptions with " +
                        "@Suppress(\"HardcodedWhiteOnSemanticAccent\")).",
            ),
        )
    }

    private fun containsDirectColorWhite(expression: KtExpression): Boolean =
        isDirectColorWhite(expression) ||
            expression
                .collectDescendantsOfType<KtDotQualifiedExpression>()
                .any { isDirectColorWhite(it) }

    private fun isDirectColorWhite(expression: KtExpression): Boolean {
        val dotExpr = expression as? KtDotQualifiedExpression
        val isLiteralWhite = dotExpr?.text?.filterNot(Char::isWhitespace) == COLOR_WHITE_LITERAL
        // Ignore translucent overlays like Color.White.copy(alpha = 0.72f).
        val parentDot = dotExpr?.parent as? KtDotQualifiedExpression
        val isReceiverOfCall = parentDot != null && parentDot.receiverExpression === dotExpr
        return isLiteralWhite && !isReceiverOfCall
    }

    private fun collectLocalValInitializers(function: KtNamedFunction?): Map<String, KtExpression> {
        val body = function?.bodyExpression ?: return emptyMap()
        val result = mutableMapOf<String, KtExpression>()
        body.collectDescendantsOfType<KtProperty>().forEach { property ->
            val name = property.name
            val initializer = property.initializer
            if (name != null && initializer != null) {
                result.putIfAbsent(name, initializer)
            }
        }
        return result
    }

    private fun findEnclosingSemanticAccent(
        call: KtCallExpression,
        localVals: Map<String, KtExpression>,
    ): String? =
        generateSequence(call.parent) { it.parent }
            .takeWhile { it !is KtNamedFunction && it !is KtClassOrObject }
            .filterIsInstance<KtCallExpression>()
            .firstNotNullOfOrNull { containerCall ->
                containerCall.valueArguments.firstNotNullOfOrNull { arg -> inspectContainerArg(arg, localVals) }
            }

    private fun inspectContainerArg(
        arg: KtValueArgument,
        localVals: Map<String, KtExpression>,
    ): String? {
        val argName = arg.getArgumentName()?.asName?.asString()
        val argExpr = arg.getArgumentExpression() ?: return null
        return when {
            argName in CONTAINER_COLOR_ARG_NAMES -> resolveSemanticAccentToken(argExpr, localVals, mutableSetOf())
            argName == "modifier" || argName == null -> findBackgroundSemanticAccent(argExpr, localVals)
            else -> null
        }
    }

    private fun findBackgroundSemanticAccent(
        modifierExpr: KtExpression,
        localVals: Map<String, KtExpression>,
    ): String? {
        val backgroundCalls =
            buildList {
                if (modifierExpr is KtCallExpression && modifierExpr.calleeExpression?.text == BACKGROUND_CALL_NAME) {
                    add(modifierExpr)
                }
                addAll(
                    modifierExpr
                        .collectDescendantsOfType<KtCallExpression>()
                        .filter { it.calleeExpression?.text == BACKGROUND_CALL_NAME },
                )
            }
        return backgroundCalls.firstNotNullOfOrNull { bgCall ->
            val bgColorExpr =
                bgCall.valueArguments
                    .firstOrNull { it.getArgumentName()?.asName?.asString() == "color" }
                    ?.getArgumentExpression()
                    ?: bgCall.valueArguments.firstOrNull()?.getArgumentExpression()
            resolveSemanticAccentToken(bgColorExpr, localVals, mutableSetOf())
        }
    }

    private fun resolveSemanticAccentToken(
        expression: KtExpression?,
        localVals: Map<String, KtExpression>,
        visited: MutableSet<String>,
    ): String? {
        if (expression == null) return null
        return when (expression) {
            is KtDotQualifiedExpression -> {
                val selectorName = expression.selectorExpression?.text?.trim()
                if (selectorName in SEMANTIC_ACCENT_TOKENS) selectorName else null
            }
            is KtNameReferenceExpression -> {
                val refName = expression.getReferencedName()
                if (refName in visited) {
                    null
                } else {
                    visited += refName
                    resolveSemanticAccentToken(localVals[refName], localVals, visited)
                }
            }
            is KtIfExpression -> {
                resolveSemanticAccentToken(expression.then, localVals, visited)
                    ?: resolveSemanticAccentToken(expression.`else`, localVals, visited)
            }
            is KtWhenExpression -> {
                expression.entries.firstNotNullOfOrNull { entry ->
                    resolveSemanticAccentToken(entry.expression, localVals, visited)
                }
            }
            else -> null
        }
    }

    private companion object {
        const val COMPOSE_IMPORT_PREFIX = "androidx.compose."
        const val COLOR_WHITE_LITERAL = "Color.White"
        const val BACKGROUND_CALL_NAME = "background"

        val FOREGROUND_COMPOSABLE_NAMES = setOf("Text", "BasicText", "Icon")
        val CONTAINER_COLOR_ARG_NAMES = setOf("color", "containerColor")
        val SEMANTIC_ACCENT_TOKENS = setOf("primary", "error", "coral", "tertiary")
    }
}
