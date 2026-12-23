package com.sraddons.feature.cooldown

import com.sraddons.feature.partycommands.utils.noControlCodes

/** The two shortcuts represent the player's cooldown, even after changing pets. */
internal enum class PetMenu {
    SKYBLOCK,
    EQUIPMENT,
    PETS,
    OTHER,
    ;

    fun isCandidate(slot: Int): Boolean =
        when (this) {
            SKYBLOCK -> slot == 30
            EQUIPMENT -> slot == 47
            PETS -> slot in 10..43 && slot % 9 in 1..7
            OTHER -> false
        }

    fun showsRekindle(
        name: String,
        phoenix: Boolean,
    ): Boolean {
        val label = name.noControlCodes.trim()
        return when (this) {
            SKYBLOCK -> label == "Pets"
            EQUIPMENT -> level.containsMatchIn(label) || phoenix
            PETS -> phoenix || phoenixName.matches(label)
            OTHER -> false
        }
    }

    companion object {
        private const val PAGE = """\(\d+/\d+\)"""
        private val pets = Regex("""(?:$PAGE\s+)?Pets(?::\s*".*")?(?:\s+$PAGE)?""")
        private const val LEVEL = """^[\p{S}\p{Co}\s]*\[Lvl [\d,]+]\s+(?:\[[\d,]+[\p{S}\p{Co}]*]\s+)?"""
        private val level = Regex(LEVEL)
        private val phoenixName = Regex("""${LEVEL}Phoenix[\p{S}\p{Co}\s]*""")

        private val phoenixType = Regex(""""type"\s*:\s*"PHOENIX"""")

        fun petAbility(info: String): Ability? = if (phoenixType.containsMatchIn(info)) Ability.PHOENIX else null

        fun fromTitle(title: String): PetMenu =
            when (val name = title.noControlCodes.trim()) {
                "SkyBlock Menu" -> SKYBLOCK
                "Stats & Equipment" -> EQUIPMENT
                else -> if (pets.matches(name)) PETS else OTHER
            }
    }
}
