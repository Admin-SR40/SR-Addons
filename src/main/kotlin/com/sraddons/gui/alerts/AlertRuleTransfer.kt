package com.sraddons.gui.alerts

import com.google.gson.JsonObject
import com.sraddons.config.AlertSound
import com.sraddons.config.ChatAlertRule
import com.sraddons.config.KeywordMatchMode
import com.sraddons.gui.rules.RuleClipboard

internal object AlertRuleTransfer : RuleClipboard<ChatAlertRule>("sraddons.alerts.v1") {
    private val soundId = Regex("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+")

    override fun read(obj: JsonObject) =
        ChatAlertRule(
            enabled = obj.boolean("enabled"),
            keyword = obj.string("keyword"),
            subtitle = obj.string("subtitle"),
            cooldown = obj.number("cooldown", 0..Int.MAX_VALUE),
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
