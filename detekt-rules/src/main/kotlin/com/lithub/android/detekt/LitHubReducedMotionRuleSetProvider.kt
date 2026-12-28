package com.lithub.android.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

class LitHubReducedMotionRuleSetProvider : RuleSetProvider {
    override val ruleSetId: String = "lithub-reduced-motion"

    override fun instance(config: Config): RuleSet =
        RuleSet(
            ruleSetId,
            listOf(
                LitHubReducedMotionGuardrail(config),
            ),
        )
}
