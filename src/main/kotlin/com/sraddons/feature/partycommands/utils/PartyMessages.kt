package com.sraddons.feature.partycommands.utils

internal object PartyMessages {
    const val PLAYER = "(?:♲ )?(?:\\[[A-Za-z0-9+ ]+] )?(\\w{1,16})"
    val player = Regex(PLAYER)
    val joinedSelf = Regex("You have joined $PLAYER's? party!")
    val finderJoin = Regex("Party Finder > $PLAYER joined the (?:(?:dungeon|kuudra) )?group!(?: \\([^()]*\\))?")
    val notInParty = Regex("You are not (?:currently )?in a party(?: right now)?\\.")
    val separator = Regex("[-▬─═=\\s]+")
    private val trigger = Regex("Party > $PLAYER: (.+)")

    fun contentLines(text: String): List<String> =
        text.lines().map { it.trim() }.filterNot { it.noControlCodes.isBlank() || separator.matches(it.noControlCodes) }

    fun partyTrigger(
        text: String,
        self: String,
        prefix: String = "!",
    ): Pair<String, String>? {
        val (sender, command) = trigger.matchEntire(text)?.destructured ?: return null
        if (sender.equals(self, ignoreCase = true)) return null
        if (prefix.isBlank()) return null
        val word =
            when {
                command.startsWith(prefix) -> command.removePrefix(prefix)
                command.startsWith("!") -> command.removePrefix("!")
                else -> return null
            }.lowercase()
        if (word != "cancel" && word != "mod") return null
        return sender to word
    }
}

internal data class PartyMember(
    val name: String,
    val display: String,
    val offline: Boolean,
)

internal data class PartyRoster(
    val leader: String,
    val members: List<PartyMember>,
)

/** Hypixel sends /p list as separate chat lines or as one multiline component. */
internal class PartyListParser {
    private var expected = 0
    private var leader: String? = null
    private val members = mutableListOf<PartyMember>()

    val started: Boolean get() = expected > 0

    fun roster(): PartyRoster? {
        val owner = leader ?: return null
        if (members.size != expected) return null
        return PartyRoster(owner, members.toList())
    }

    /** Ignore unrelated chat and never commit partially parsed packets. */
    fun accept(lines: List<String>): Boolean {
        if (lines.isEmpty()) return false
        val count =
            header
                .matchEntire(lines.first().noControlCodes)
                ?.groupValues
                ?.get(1)
                ?.toIntOrNull()
        val size = count ?: expected
        if (size <= 0) return false
        val pending = if (count == null) members.toMutableList() else mutableListOf()
        var owner = if (count == null) leader else null
        for (line in if (count == null) lines else lines.drop(1)) {
            val role = line.substringBefore(':').noControlCodes
            if (role != "Party Leader" && role != "Party Moderators" && role != "Party Members") return false
            val entries = line.substringAfter(':', "").split('●').filter { it.noControlCodes.isNotBlank() }
            if (entries.isEmpty()) return false
            for (entry in entries) {
                val display = entry.noControlCodes.trim()
                val name =
                    PartyMessages.player
                        .matchEntire(display)
                        ?.groupValues
                        ?.get(1) ?: return false
                if (pending.any { it.name.equals(name, ignoreCase = true) }) return false
                if (role == "Party Leader") {
                    if (owner != null) return false
                    owner = name
                }
                pending.add(PartyMember(name, display, entry.trimEnd().endsWith("§c", ignoreCase = true)))
            }
        }
        if (pending.size > size) return false
        expected = size
        leader = owner
        members.clear()
        members.addAll(pending)
        return true
    }

    private companion object {
        val header = Regex("Party Members \\((\\d+)\\)")
    }
}
