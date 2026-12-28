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
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType

/**
 * Enforces `:core:designsystem` UI wrapper usage and `LitHubTopAppBar` inset hygiene via AST analysis.
 *
 * Flags:
 * 1. Fully-qualified calls to forbidden raw Material3 / platform UI primitives outside
 *    `com.lithub.android.core.designsystem` (complementing `style.ForbiddenImport`).
 * 2. `LitHubTopAppBar` calls passing `statusBarsPadding()` in `modifier` or overriding
 *    `windowInsets` with zero `WindowInsets(...)`, which bypasses `defaultLitHubTopAppBarWindowInsets()`
 *    (Zen-mode status bar hiding and display cutout handling).
 *
 * Intentional exceptions (such as a `LitHubTopAppBar` nested inside a container that already
 * applies `topSafeInsets` or `defaultLitHubTopAppBarWindowInsets()`) may be suppressed locally
 * with `@Suppress("LitHubDesignSystemGuardrail")`.
 */
class LitHubDesignSystemGuardrail(
    config: Config = Config.empty,
) : Rule(config) {
    override val issue: Issue =
        Issue(
            id = "LitHubDesignSystemGuardrail",
            severity = Severity.Defect,
            description =
                "Use :core:designsystem wrappers instead of raw Material3/platform UI primitives, and let " +
                    "LitHubTopAppBar use defaultLitHubTopAppBarWindowInsets() instead of " +
                    "Modifier.statusBarsPadding() or zero WindowInsets(...).",
            debt = Debt.TEN_MINS,
        )

    private var isDesignSystemPackage: Boolean = false

    override fun visitKtFile(file: KtFile) {
        isDesignSystemPackage = file.packageFqName.asString().startsWith(DESIGN_SYSTEM_PACKAGE_PREFIX)
        super.visitKtFile(file)
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)

        val calleeName = expression.calleeExpression?.text ?: return

        if (!isDesignSystemPackage) {
            inspectFullyQualifiedRawPrimitiveCall(expression, calleeName)
        }

        if (calleeName == TOP_APP_BAR_NAME) {
            inspectLitHubTopAppBarCall(expression)
        }
    }

    private fun inspectFullyQualifiedRawPrimitiveCall(
        expression: KtCallExpression,
        calleeName: String,
    ) {
        val parent = expression.parent as? KtDotQualifiedExpression
        if (parent == null || parent.selectorExpression !== expression) return

        val receiver = parent.receiverExpression.text.filterNot(Char::isWhitespace)
        val qualifiedName = "$receiver.$calleeName"
        val remediation = FORBIDDEN_QUALIFIED_CALLS[qualifiedName] ?: return

        report(
            CodeSmell(
                issue = issue,
                entity = Entity.from(parent),
                message = "Forbidden fully-qualified call to $qualifiedName. $remediation",
            ),
        )
    }

    private fun inspectLitHubTopAppBarCall(expression: KtCallExpression) {
        val args = expression.valueArguments
        val modifierArg =
            args
                .firstOrNull { it.getArgumentName()?.asName?.asString() == "modifier" }
                ?.getArgumentExpression()
        val windowInsetsArg =
            args
                .firstOrNull { it.getArgumentName()?.asName?.asString() == "windowInsets" }
                ?.getArgumentExpression()

        val hasStatusBarsPadding = modifierArg != null && containsStatusBarsPaddingCall(modifierArg)
        val hasZeroWindowInsets = windowInsetsArg != null && isZeroWindowInsetsExpression(windowInsetsArg)

        if (!hasStatusBarsPadding && !hasZeroWindowInsets) return

        val message =
            when {
                hasStatusBarsPadding && hasZeroWindowInsets ->
                    "LitHubTopAppBar overrides defaultLitHubTopAppBarWindowInsets() with " +
                        "Modifier.statusBarsPadding() and zero WindowInsets(...). Remove both arguments so " +
                        "Zen-mode status bars and display cutouts are handled consistently."
                hasStatusBarsPadding ->
                    "LitHubTopAppBar must not apply Modifier.statusBarsPadding(). Omit statusBarsPadding() so " +
                        "defaultLitHubTopAppBarWindowInsets() handles Zen-mode status bars and display cutouts."
                else ->
                    "LitHubTopAppBar overrides windowInsets with zero WindowInsets(...). Omit windowInsets to use " +
                        "defaultLitHubTopAppBarWindowInsets() (or suppress with " +
                        "@Suppress(\"LitHubDesignSystemGuardrail\") when a parent container already applies " +
                        "top insets)."
            }

        report(
            CodeSmell(
                issue = issue,
                entity = Entity.from(expression),
                message = message,
            ),
        )
    }

    private fun containsStatusBarsPaddingCall(expression: KtExpression): Boolean =
        (expression is KtCallExpression && expression.calleeExpression?.text == STATUS_BARS_PADDING_NAME) ||
            expression
                .collectDescendantsOfType<KtCallExpression>()
                .any { it.calleeExpression?.text == STATUS_BARS_PADDING_NAME }

    private fun isZeroWindowInsetsExpression(expression: KtExpression): Boolean {
        val call =
            when (expression) {
                is KtCallExpression -> expression
                is KtDotQualifiedExpression -> expression.selectorExpression as? KtCallExpression
                else -> null
            }
        val args = call?.takeIf { it.calleeExpression?.text == WINDOW_INSETS_NAME }?.valueArguments
        return !args.isNullOrEmpty() &&
            args.all { arg ->
                val argExpr = arg.getArgumentExpression()
                argExpr != null && argExpr.text.filterNot(Char::isWhitespace) in ZERO_INSET_LITERALS
            }
    }

    private companion object {
        const val DESIGN_SYSTEM_PACKAGE_PREFIX = "com.lithub.android.core.designsystem"
        const val TOP_APP_BAR_NAME = "LitHubTopAppBar"
        const val STATUS_BARS_PADDING_NAME = "statusBarsPadding"
        const val WINDOW_INSETS_NAME = "WindowInsets"

        val ZERO_INSET_LITERALS = setOf("0", "0.dp", "0f", "0.0.dp", "0.0f")

        val FORBIDDEN_QUALIFIED_CALLS =
            mapOf(
                "androidx.compose.material3.OutlinedTextField" to
                    "Use LitHubOutlinedTextField from :core:designsystem instead.",
                "androidx.compose.material3.DropdownMenu" to
                    "Use LitHubDropdownMenu from :core:designsystem instead.",
                "androidx.compose.material3.DropdownMenuItem" to
                    "Use LitHubDropdownMenuItem from :core:designsystem instead.",
                "androidx.compose.material3.TopAppBar" to
                    "Use LitHubTopAppBar from :core:designsystem instead.",
                "androidx.compose.material3.ModalBottomSheet" to
                    "Use LitHubModalBottomSheet from :core:designsystem instead.",
                "androidx.activity.compose.BackHandler" to
                    "Use LitHubPredictiveBackContainer or LitHubBackHandler from :core:designsystem instead.",
            )
    }
}
