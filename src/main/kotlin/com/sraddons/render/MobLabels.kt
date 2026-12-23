package com.sraddons.render

import com.sraddons.feature.partycommands.utils.noControlCodes

internal object MobLabels {
    private val ownerLabel = Regex("""[\p{S}\p{Co}\s]*([a-zA-Z0-9_]{1,16})['’]s?\s+SLAYER\s+BOSS[\p{S}\p{Co}\s]*""")
    private val legacyOwnerLabel = Regex(""".*Spawned by:\s*([a-zA-Z0-9_]{1,16})""")

    // Overload critical hits also use ✯, including compact values and extra damage icons.
    private val damage = Regex("""[✧✯]?[0-9,. ]+[kKmMbBtTqQ]?[✯✧❤+⚔☄♞✷ﬗ\uE010 ]*""")

    fun slayerOwner(label: String): String? {
        val text = label.clean()
        val pattern =
            when {
                "SLAYER" in text -> ownerLabel
                "Spawned by:" in text -> legacyOwnerLabel
                else -> return null
            }
        return pattern.matchEntire(text.trim())?.groupValues?.get(1)
    }

    // Shadow Assassins use a player profile, even when the floating ✯ label is absent.
    private const val ASSASSIN = "Shadow Assassin"
    private const val HP = """[0-9][0-9,.]*[kKmMbBtTqQ]?"""
    private val assassinLabel = Regex("""(?:\[Lv\d+]\s+)?(?:✯\s*)?$ASSASSIN(?:\s+$HP(?:/$HP)?[❤\uE010])?""")

    fun isShadowAssassinProfile(name: String): Boolean = name.clean().trim() == ASSASSIN

    fun isShadowAssassinLabel(label: String): Boolean = ASSASSIN in label && assassinLabel.matches(label.clean().trim())

    fun isStarred(label: String): Boolean {
        if ('✯' !in label) return false
        val name = label.clean().trim()
        if (ASSASSIN in name) return isShadowAssassinLabel(name)
        return name.any { it.isLetter() } && !damage.matches(name)
    }

    private fun String.clean(): String = if ('§' in this) noControlCodes else this
}
