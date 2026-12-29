package com.sraddons.gui.alerts

import com.google.gson.JsonObject
import com.sraddons.config.AlertSound
import com.sraddons.config.ChatAlertRule
import com.sraddons.config.KeywordMatchMode
import com.sraddons.gui.rules.RuleClipboard

internal object AlertRuleTransfer : RuleClipboard<ChatAlertRule>("sraddons.alerts.v2") {
    private val soundId = Regex("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+")

    override fun readLegacy(
        sourceFormat: String,
        obj: JsonObject,
    ): ChatAlertRule {
        require(sourceFormat == "sraddons.alerts.v1" && !obj.has("cooldownTicks"))
        val seconds = obj.number("cooldown", 0..Int.MAX_VALUE)
        obj.remove("cooldown")
        obj.addProperty("cooldownTicks", ChatAlertRule.legacyCooldownTicks(seconds))
        if (!obj.has("durationTicks")) obj.addProperty("durationTicks", ChatAlertRule.DEFAULT_DURATION_TICKS)
        return read(obj)
    }

    override fun read(obj: JsonObject): ChatAlertRule {
        require(!obj.has("cooldown"))
        return ChatAlertRule(
            enabled = obj.boolean("enabled"),
            keyword = obj.string("keyword"),
            subtitle = obj.string("subtitle"),
            cooldownTicks = obj.number("cooldownTicks", 0..Int.MAX_VALUE),
            durationTicks = obj.number("durationTicks", 1..Int.MAX_VALUE),
            matchMode = KeywordMatchMode.valueOf(obj.string("matchMode")),
            sound =
                obj["sound"]?.asJsonObject?.let { sound ->
                    AlertSound(
                        id = sound.string("id").also { require(soundId.matches(it)) },
                        volume = sound.number("volume", 0..100),
                        pitch = sound.number("pitch", 50..200),
                        plays = sound.number("plays", 1..4),
                        intervalTicks = sound.number("intervalTicks", 1..20),
                        showSubtitle = sound.boolean("showSubtitle"),
                    )
                },
        )
    }
}
