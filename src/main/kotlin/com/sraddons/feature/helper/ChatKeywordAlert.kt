package com.sraddons.feature.helper

import com.sraddons.config.ChatAlertRule
import com.sraddons.config.SRConfig
import com.sraddons.feature.partycommands.utils.COLOR_CODE_REGEX
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.Minecraft

object ChatKeywordAlert {
    private val matcher = ChatAlertMatcher()

    fun init() {
        ClientReceiveMessageEvents.GAME.register { message, _ ->
            val config = SRConfig.settings.chatAlert
            val rules = config.entries
            if (!config.enabled || rules.isEmpty()) return@register
            val text = message.string.replace(COLOR_CODE_REGEX, "").trim()
            // Use the same client clock that advances Minecraft's subtitle timer.
            val client = Minecraft.getInstance()
            val nowTick = Integer.toUnsignedLong(client.gui.hud.guiTicks)
            val rule = matcher.match(rules, text, nowTick) ?: return@register
            AlertSounds.notify(rule.subtitle, config.playSound, rule.sound, rule.durationTicks)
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
        nowTick: Long,
    ): ChatAlertRule? {
        if (rules !== current) {
            current = rules
            readyAt = LongArray(rules.size)
        }
        for ((index, rule) in rules.withIndex()) {
            if (!rule.enabled || nowTick < readyAt[index] || !rule.matches(text)) continue
            readyAt[index] = nowTick + rule.cooldownTicks
            return rule
        }
        return null
    }
}
