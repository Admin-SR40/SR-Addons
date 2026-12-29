package com.sraddons.gui.alerts

import com.sraddons.config.ChatAlertRule
import com.sraddons.config.SRConfig
import com.sraddons.gui.rules.RuleListScreen
import com.sraddons.gui.rules.modeLabel
import com.sraddons.util.TitleUtil
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

internal class AlertRulesScreen(
    parent: Screen?,
) : RuleListScreen<ChatAlertRule>(
        parent,
        Component.translatable("sraddons.rules.title"),
        SRConfig.settings.chatAlert.entries,
    ) {
    override fun matches(
        rule: ChatAlertRule,
        query: String,
    ) = rule.keyword.contains(query, ignoreCase = true) || rule.subtitle.contains(query, ignoreCase = true)

    override fun name(rule: ChatAlertRule) = Component.literal(rule.keyword)

    override fun description(rule: ChatAlertRule) =
        Component
            .translatable("sraddons.rules.summary", modeLabel(rule.matchMode), rule.cooldownTicks, rule.durationTicks)
            .append("  ")
            .append(Component.literal(TitleUtil.parseColorCodes(rule.subtitle)))

    override fun enabled(rule: ChatAlertRule) = rule.enabled

    override fun toggle(rule: ChatAlertRule) = rule.copy(enabled = !rule.enabled)

    override fun editor(
        initial: ChatAlertRule?,
        apply: (ChatAlertRule) -> Unit,
    ) = AlertRuleScreen(this, initial ?: ChatAlertRule(), apply)

    override fun save(rules: List<ChatAlertRule>) = SRConfig.saveAlertRules(rules)

    override fun encode(rules: List<ChatAlertRule>) = AlertRuleTransfer.encode(rules)

    override fun decode(text: String) = AlertRuleTransfer.decode(text)
}
