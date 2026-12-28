package com.lithub.android.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtValueArgument
import org.jetbrains.kotlin.psi.KtValueArgumentList

/**
 * Enforces DESIGN.md §4.2: interactive Compose controls must expose at least a 48dp touch target.
 *
 * Flags:
 * 1. Raw `Modifier.clickable` / `combinedClickable` / `toggleable` chains that also set a
 *    sub-48dp fixed or minimum height/size (including `heightIn` / `requiredHeightIn`) without
 *    `Modifier.litHubMinTouchTarget()`.
 * 2. Un-sized compact clickable `Row` / `Box` modifier chains that lack `litHubMinTouchTarget()`,
 *    `fillMaxWidth()`, `fillMaxSize()`, or an explicit >= 48dp height/size modifier.
 * 3. Clickable `Surface(onClick = ...)` calls whose `modifier` sets a sub-48dp fixed/min height/size
 *    without `Modifier.litHubMinTouchTarget()`.
 *
 * Intentional exceptions can be suppressed with `@Suppress("Sub48dpClickableControl")`.
 */
class Sub48dpClickableControl(
    config: Config = Config.empty,
) : Rule(config) {
    override val issue: Issue =
        Issue(
            id = "Sub48dpClickableControl",
            severity = Severity.Defect,
            description =
                "Interactive Compose controls must meet the 48dp minimum touch target (DESIGN.md §4.2). " +
                    "Wrap compact visual controls in LitHubTouchTarget or apply Modifier.litHubMinTouchTarget(). " +
                    "Suppress intentional exceptions with @Suppress(\"Sub48dpClickableControl\").",
            debt = Debt.TEN_MINS,
        )

    private var isComposeUiFile: Boolean = false

    override fun visitKtFile(file: KtFile) {
        isComposeUiFile =
            file.importDirectives.any { directive ->
                val path = directive.importPath?.pathStr ?: return@any false
                path == COMPOSE_CLICKABLE_IMPORT ||
                    path == COMPOSE_COMBINED_CLICKABLE_IMPORT ||
                    path == COMPOSE_TOGGLEABLE_IMPORT ||
                    path == COMPOSE_SURFACE_IMPORT ||
                    path.startsWith("androidx.compose.foundation.") ||
                    path.startsWith("androidx.compose.material3.")
            }
        if (!isComposeUiFile) return
        super.visitKtFile(file)
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        if (!isComposeUiFile) return

        val calleeName = expression.calleeExpression?.text ?: return
        when (calleeName) {
            in CLICKABLE_MODIFIER_NAMES -> inspectClickableModifierCall(expression)
            "Surface" -> inspectClickableSurfaceCall(expression)
        }
    }

    private fun inspectClickableModifierCall(clickableCall: KtCallExpression) {
        val rootChain = findOutermostDotChain(clickableCall) ?: return
        val chainedCalls = collectChainedCalls(rootChain)
        if (chainedCalls.any { it.calleeExpression?.text == TOUCH_TARGET_MODIFIER }) return

        val sub48Match = findSub48dpSizeCall(chainedCalls)
        if (sub48Match != null) {
            report(
                CodeSmell(
                    issue = issue,
                    entity = Entity.from(clickableCall),
                    message =
                        "Raw clickable modifier chain specifies sub-48dp size ($sub48Match). " +
                            "Wrap the visual control with LitHubTouchTarget or apply Modifier.litHubMinTouchTarget() " +
                            "(or suppress with @Suppress(\"Sub48dpClickableControl\")).",
                ),
            )
            return
        }

        val enclosingContainer = findCompactClickableContainerName(rootChain) ?: return
        if (hasExemptSizeModifier(chainedCalls)) return
        report(
            CodeSmell(
                issue = issue,
                entity = Entity.from(clickableCall),
                message =
                    "Compact clickable $enclosingContainer has no explicit 48dp minimum height or full-width sizing. " +
                        "Wrap the visual control with LitHubTouchTarget or apply Modifier.litHubMinTouchTarget() " +
                        "(or suppress with @Suppress(\"Sub48dpClickableControl\")).",
            ),
        )
    }

    private fun inspectClickableSurfaceCall(surfaceCall: KtCallExpression) {
        val args = surfaceCall.valueArguments
        val hasOnClick = args.any { it.getArgumentName()?.asName?.asString() == "onClick" }
        if (!hasOnClick) return

        val modifierArg =
            args
                .firstOrNull { it.getArgumentName()?.asName?.asString() == "modifier" }
                ?.getArgumentExpression()
                ?: return

        val chainedCalls = collectChainedCalls(modifierArg)
        if (chainedCalls.any { it.calleeExpression?.text == TOUCH_TARGET_MODIFIER }) return

        val sub48Match = findSub48dpSizeCall(chainedCalls) ?: return
        report(
            CodeSmell(
                issue = issue,
                entity = Entity.from(surfaceCall),
                message =
                    "Clickable Surface specifies sub-48dp size ($sub48Match). " +
                        "Wrap the compact visual Surface inside LitHubTouchTarget(onClick = ...) or apply " +
                        "Modifier.litHubMinTouchTarget() (or suppress with @Suppress(\"Sub48dpClickableControl\")).",
            ),
        )
    }

    private fun findOutermostDotChain(call: KtCallExpression): KtDotQualifiedExpression? {
        var current: KtExpression = call
        var outermost: KtDotQualifiedExpression? = null
        while (current.parent is KtDotQualifiedExpression) {
            val parent = current.parent as KtDotQualifiedExpression
            outermost = parent
            current = parent
        }
        return outermost
    }

    private fun collectChainedCalls(expr: KtExpression): List<KtCallExpression> {
        val calls = mutableListOf<KtCallExpression>()

        fun walk(node: KtExpression?) {
            when (node) {
                is KtDotQualifiedExpression -> {
                    walk(node.receiverExpression)
                    walk(node.selectorExpression)
                }
                is KtCallExpression -> calls += node
            }
        }
        walk(expr)
        return calls
    }

    private fun findSub48dpSizeCall(calls: List<KtCallExpression>): String? {
        for (call in calls) {
            val name = call.calleeExpression?.text ?: continue
            when (name) {
                "height", "requiredHeight", "size", "requiredSize" -> {
                    val value = extractFirstDpLiteral(call)
                    if (value != null && value < MIN_TOUCH_TARGET_DP) {
                        return ".$name(${formatDp(value)}.dp)"
                    }
                }
                "heightIn", "requiredHeightIn" -> {
                    val minHeight = extractMinDpLiteral(call)
                    if (minHeight != null && minHeight < MIN_TOUCH_TARGET_DP) {
                        return ".$name(min = ${formatDp(minHeight)}.dp)"
                    }
                }
                "defaultMinSize", "sizeIn" -> {
                    val minHeight = extractNamedDpLiteral(call, "minHeight")
                    if (minHeight != null && minHeight < MIN_TOUCH_TARGET_DP) {
                        return ".$name(minHeight = ${formatDp(minHeight)}.dp)"
                    }
                }
            }
        }
        return null
    }

    private fun findCompactClickableContainerName(rootChain: KtDotQualifiedExpression): String? {
        val valueArg = rootChain.parent as? KtValueArgument
        val argList = valueArg?.parent as? KtValueArgumentList
        val enclosingCall = argList?.parent as? KtCallExpression
        return enclosingCall?.calleeExpression?.text?.takeIf { it in COMPACT_CONTAINER_NAMES }
    }

    private fun hasExemptSizeModifier(calls: List<KtCallExpression>): Boolean =
        calls.any { call ->
            val name = call.calleeExpression?.text
            when (name) {
                in EXEMPT_LAYOUT_MODIFIER_NAMES -> true
                "height", "requiredHeight", "size", "requiredSize" -> {
                    val value = extractFirstDpLiteral(call)
                    (value != null && value >= MIN_TOUCH_TARGET_DP) || hasTouchTargetConstantArg(call)
                }
                "heightIn", "requiredHeightIn" -> {
                    val minHeight = extractMinDpLiteral(call)
                    (minHeight != null && minHeight >= MIN_TOUCH_TARGET_DP) || hasTouchTargetConstantArg(call, "min")
                }
                "defaultMinSize", "sizeIn" -> {
                    val minHeight = extractNamedDpLiteral(call, "minHeight")
                    (minHeight != null && minHeight >= MIN_TOUCH_TARGET_DP) ||
                        hasTouchTargetConstantArg(call, "minHeight")
                }
                else -> false
            }
        }

    private fun hasTouchTargetConstantArg(
        call: KtCallExpression,
        namedParam: String? = null,
    ): Boolean =
        call.valueArguments.any { arg ->
            val argName = arg.getArgumentName()?.asName?.asString()
            val nameMatches = namedParam == null || argName == namedParam || argName == null
            nameMatches && arg.getArgumentExpression()?.text?.trim() == TOUCH_TARGET_SIZE_CONSTANT
        }

    private fun extractMinDpLiteral(call: KtCallExpression): Double? {
        val args = call.valueArguments
        val minArg =
            args.firstOrNull { it.getArgumentName()?.asName?.asString() == "min" }
                ?: args.firstOrNull()?.takeIf { it.getArgumentName() == null }
        return parseDpLiteral(minArg?.getArgumentExpression()?.text)
    }

    private fun extractFirstDpLiteral(call: KtCallExpression): Double? {
        val args = call.valueArguments
        val heightArg =
            args.firstOrNull { it.getArgumentName()?.asName?.asString() == "height" }
                ?: args.firstOrNull { it.getArgumentName() == null }
                ?: return null
        return parseDpLiteral(heightArg.getArgumentExpression()?.text)
    }

    private fun extractNamedDpLiteral(
        call: KtCallExpression,
        paramName: String,
    ): Double? {
        val arg =
            call.valueArguments.firstOrNull { it.getArgumentName()?.asName?.asString() == paramName }
                ?: return null
        return parseDpLiteral(arg.getArgumentExpression()?.text)
    }

    private fun parseDpLiteral(raw: String?): Double? {
        if (raw == null) return null
        val match = DP_LITERAL_REGEX.matchEntire(raw.trim()) ?: return null
        return match.groupValues[1].toDoubleOrNull()
    }

    private fun formatDp(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

    private companion object {
        const val MIN_TOUCH_TARGET_DP = 48.0
        const val TOUCH_TARGET_MODIFIER = "litHubMinTouchTarget"
        const val TOUCH_TARGET_SIZE_CONSTANT = "LitHubMinTouchTargetSize"
        const val COMPOSE_CLICKABLE_IMPORT = "androidx.compose.foundation.clickable"
        const val COMPOSE_COMBINED_CLICKABLE_IMPORT = "androidx.compose.foundation.combinedClickable"
        const val COMPOSE_TOGGLEABLE_IMPORT = "androidx.compose.foundation.selection.toggleable"
        const val COMPOSE_SURFACE_IMPORT = "androidx.compose.material3.Surface"
        val CLICKABLE_MODIFIER_NAMES = setOf("clickable", "combinedClickable", "toggleable")
        val COMPACT_CONTAINER_NAMES = setOf("Row", "Box")
        val EXEMPT_LAYOUT_MODIFIER_NAMES =
            setOf("fillMaxWidth", "fillMaxSize", "minimumInteractiveComponentSize")
        val DP_LITERAL_REGEX = Regex("""(\d+(?:\.\d+)?)\.dp""")
    }
}
