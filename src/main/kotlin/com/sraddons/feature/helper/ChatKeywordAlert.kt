package com.sraddons.feature.helper

import com.sraddons.config.ChatAlertRule
import com.sraddons.config.SRConfig
import com.sraddons.feature.partycommands.utils.COLOR_CODE_REGEX
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents

object ChatKeywordAlert {
    private val matcher = ChatAlertMatcher()

    fun init() {
        ClientReceiveMessageEvents.GAME.register { message, _ ->
            val config = SRConfig.settings.chatAlert
            val rules = config.entries
            if (!config.enabled || rules.isEmpty()) return@register
            val text = message.string.replace(COLOR_CODE_REGEX, "").trim()
            val rule = matcher.match(rules, text, System.currentTimeMillis()) ?: return@register
            AlertSounds.notify(rule.subtitle, config.playSound, rule.sound)
        }
    }
}

/** One timer per list position, including duplicate rules. Edits publish a new list. */
internal class ChatAlertMatcher {
    private var current: List<ChatAlertRule> = emptyList()
    private var readyAt = LongArray(0)

    @Synchronized
    fun match(
        rules: List<ChatAlertRule>,
        text: String,
        nowMs: Long,
    ): ChatAlertRule? {
        if (rules !== current) {
            current = rules
            readyAt = LongArray(rules.size)
        }
        for ((index, rule) in rules.withIndex()) {
            if (!rule.enabled || nowMs < readyAt[index] || !rule.matches(text)) continue
            readyAt[index] = nowMs + rule.cooldown * 1_000L
            return rule
        }
        return null
    }
}
