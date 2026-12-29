package com.sraddons.gui.party

import com.sraddons.feature.partycommands.utils.FloorData

/** One switch can gate multiple invocations, including !cd, !countdown and !clear. */
internal class PartyCommandOption(
    val key: String,
    val group: String,
    val commands: List<String>,
    val name: String,
    val description: String,
) {
    fun matches(
        query: String,
        prefix: String,
    ): Boolean {
        val term = query.trim()
        if (term.isEmpty()) return true
        val literal = if (term.startsWith(prefix)) term.removePrefix(prefix) else term.removePrefix("!")
        if (literal.length != term.length) return commands.any { it.startsWith(literal, ignoreCase = true) }
        return commands.any { it.contains(term, ignoreCase = true) } ||
            name.contains(term, ignoreCase = true) ||
            description.contains(term, ignoreCase = true) ||
            key.contains(term, ignoreCase = true)
    }

    // Old YACL stored "8ball", while the command handler checked "eightball".
    fun enabled(disabled: Set<String>) = key !in disabled && (key != "8ball" || "eightball" !in disabled)

    fun setEnabled(
        disabled: MutableSet<String>,
        enable: Boolean,
    ) {
        if (enable) {
            disabled.remove(key)
            if (key == "8ball") disabled.remove("eightball")
        } else if (enabled(disabled)) {
            disabled.add(key)
        }
    }
}

internal fun List<PartyCommandOption>.matchingCommands(
    group: String,
    query: String,
    prefix: String,
    enabledOnly: Boolean,
    disabled: Set<String>,
) = filter { (group == "all" || group == it.group) && (!enabledOnly || it.enabled(disabled)) && it.matches(query, prefix) }

internal fun partyCommandOptions(
    aliases: Map<String, List<String>>,
    translate: (String) -> String,
): List<PartyCommandOption> =
    buildList {
        fun option(
            group: String,
            key: String,
            command: String = key,
        ) {
            val commands =
                buildList {
                    add(command)
                    addAll(aliases[command].orEmpty())
                    if (key == "countdown") add("clear")
                }
            val label = "sraddons.gui.pc.toggle.$key"
            add(PartyCommandOption(key, group, commands, translate(label), translate("$label.desc")))
        }

        val party =
            listOf("warp", "allinvite", "kick", "kickoffline", "kickall", "promote", "demote", "transfer", "disband", "invite", "leave")
        party.forEach { option("party_mgmt", it) }
        FloorData.INSTANCES.keys.forEach { option("queue.${it.first()}", it) }
        listOf("help", "ping", "tps", "fps", "time", "location", "coords", "holding", "status").forEach {
            option("info", it)
        }
        option("info", "countdown", "cd")
        option("fun", "coinflip", "fun cf")
        listOf("8ball", "dice", "boop", "random").forEach { option("fun", it, "fun $it") }
    }
