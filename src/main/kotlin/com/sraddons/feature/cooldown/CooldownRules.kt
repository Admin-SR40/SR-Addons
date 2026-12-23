package com.sraddons.feature.cooldown

import com.sraddons.feature.helper.RagnarockCast
import com.sraddons.feature.partycommands.utils.noControlCodes
import kotlin.math.roundToLong

/** Distinguish the two Gyro abilities, but share cooldowns across upgraded copies of an item. */
internal enum class Ability(
    val title: String,
    val baseSeconds: Int,
    val buffSeconds: Int = 0,
) {
    RAGNAROCK("Ragnarock", 20, buffSeconds = 10),
    ICE_SPRAY("Ice Spray", 5),
    GRAVITY_STORM("Gravity Storm", 30),
    CELLS_ALIGNMENT("Cells Alignment", 10),
    BONZO("Clownin' Around", 360),
    SPIRIT("Second Wind", 30),
    PHOENIX("Rekindle", 60),
    TUBA("Howl", 20, buffSeconds = 30),
    SOS("Deploy", 10),
    ;

    val isMask: Boolean get() = this == BONZO || this == SPIRIT

    /** On Bonzo's Mask the server already includes the player's Catacombs reduction in the lore. */
    fun cooldownMillis(lore: Sequence<String>): Long {
        var section: Boolean? = null
        for (raw in lore) {
            if ("Ability:" !in raw && "Cooldown:" !in raw) continue
            val line = raw.noControlCodes.trim()
            if ("Ability:" in line) {
                section = line.substringAfter("Ability:").trimStart().startsWith(title, ignoreCase = true)
                continue
            }
            if (section == false || (section == null && (this == GRAVITY_STORM || this == CELLS_ALIGNMENT))) continue
            val seconds =
                cooldown
                    .matchEntire(line)
                    ?.groupValues
                    ?.get(1)
                    ?.toDoubleOrNull() ?: continue
            if (seconds in 0.1..600.0) return (seconds * 1_000).roundToLong()
        }
        return baseSeconds * 1_000L
    }

    companion object {
        private val cooldown = Regex("""Cooldown:\s*(\d+(?:\.\d+)?)s""")
        private val aligned = Regex("""You aligned (?:yourself|\d+ other players?)!""")
        private val spirit = Regex("""Second Wind Activated! Your (?:[\p{S}\p{Co}] )?Spirit Mask saved your life!""")
        private val bonzo = Regex("""Your (?:[\p{S}\p{Co}] )?Bonzo['’]s Mask saved your life!""")
        private val manaSpent = Regex("""-[\d,]+ Mana \((Ice Spray|Gravity Storm|Cells Alignment|Howl|Deploy)\)""")

        fun primary(id: String): Ability? =
            when (id) {
                "RAGNAROCK_AXE" -> RAGNAROCK
                "WEIRDER_TUBA" -> TUBA
                "SOS_FLARE" -> SOS
                "GYROKINETIC_WAND" -> GRAVITY_STORM
                "ICE_SPRAY_WAND", "STARRED_ICE_SPRAY_WAND" -> ICE_SPRAY
                "BONZO_MASK", "STARRED_BONZO_MASK" -> BONZO
                "SPIRIT_MASK", "STARRED_SPIRIT_MASK" -> SPIRIT
                else -> null
            }

        fun fromChat(text: String): Ability? =
            when {
                text.startsWith("Second Wind") && spirit.matches(text) -> SPIRIT
                text == "Your Phoenix Pet saved you from certain death!" -> PHOENIX
                text == "Your previous SOS Flare was removed!" -> SOS
                text.startsWith("Your ") && bonzo.matches(text) -> BONZO
                text.startsWith("You aligned ") && aligned.matches(text) -> CELLS_ALIGNMENT
                else -> null
            }

        fun fromActionBar(text: String): Ability? {
            if (" Mana (" !in text) return null
            val title = manaSpent.find(text)?.groupValues?.get(1) ?: return null
            return entries.firstOrNull { it.title == title }
        }

        fun fromSound(
            id: String,
            pitch: Float,
            volume: Float,
        ): Ability? =
            when {
                id == "minecraft:entity.firework_rocket.launch" && volume == 3f && pitch == 1f -> SOS
                id == "minecraft:entity.wolf.death" && volume == 0.5f -> TUBA
                RagnarockCast.isHowl(id) && pitch != RagnarockCast.PITCH -> TUBA
                volume != 1f -> null
                id == "minecraft:entity.ender_dragon.growl" && pitch == 1f -> ICE_SPRAY
                id == "minecraft:entity.enderman.teleport" && pitch == 0.61904764f -> GRAVITY_STORM
                else -> null
            }
    }
}

internal object MageReduction {
    const val SOLO_MESSAGE = "Your Mage stats are doubled because you are the only player using this class!"
    private val mage = Regex("""\[\d+] (?:\[[^]]+] )?(\w{1,16})\s[^()]*\(Mage ([IVXL]+|\d+)\)""")

    fun percent(
        tab: Sequence<String>,
        player: String,
        solo: Boolean,
    ): Int {
        for (entry in tab) {
            if ("(Mage " !in entry || player !in entry) continue
            val (name, level) = mage.matchEntire(entry.noControlCodes.trim())?.destructured ?: continue
            if (name != player) continue
            val number = level.toIntOrNull() ?: roman(level)
            if (number in 0..50) return (if (solo) 50 else 25) + number / 2
        }
        return 0
    }

    private fun roman(value: String): Int {
        var previous = 0
        var total = 0
        for (char in value.reversed()) {
            val next =
                when (char) {
                    'I' -> 1
                    'V' -> 5
                    'X' -> 10
                    else -> 50
                }
            total += if (next < previous) -next else next
            previous = next
        }
        return total
    }
}
