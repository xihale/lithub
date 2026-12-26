package com.lithub.android.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

class LitHubTouchTargetRuleSetProvider : RuleSetProvider {
    override val ruleSetId: String = "lithub-touch-target"

    override fun instance(config: Config): RuleSet =
        RuleSet(
            ruleSetId,
            listOf(
                Sub48dpClickableControl(config),
            ),
        )
}
