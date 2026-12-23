package com.sraddons.feature.partycommands.utils

object PartyUtils {
    private val members = mutableListOf<String>()
    private val memberColors = mutableMapOf<String, String>()
    private val offlineMembers = mutableSetOf<String>()

    fun getMembers(): List<String> = synchronized(this) { members.toList() }

    private fun cleanPlayerName(name: String): String =
        PartyMessages.player
            .matchEntire(name.noControlCodes.trim())
            ?.groupValues
            ?.get(1)
            .orEmpty()

    @Synchronized
    internal fun replaceRoster(roster: PartyRoster) {
        disband()
        partyLeader = roster.leader
        for (member in roster.members) {
            addMember(member.name, member.display)
            if (member.offline) markOffline(member.name)
        }
    }

    var partyLeader: String? = null
        @Synchronized internal set

        @Synchronized get

    var isInParty: Boolean = false
        @Synchronized internal set

        @Synchronized get

    fun isLeader(): Boolean =
        synchronized(this) {
            isInParty && partyLeader?.equals(mc.player?.name?.string, ignoreCase = true) == true
        }

    fun addMember(
        playerName: String,
        coloredName: String? = null,
    ) {
        synchronized(this) {
            val cleanName = cleanPlayerName(playerName)
            if (cleanName.isEmpty()) return
            isInParty = true
            markOnline(cleanName)
            if (members.none { it.equals(cleanName, ignoreCase = true) }) {
                members.add(cleanName)
            }
            if (coloredName != null) {
                memberColors[cleanName] = coloredName
            }
        }
    }

    fun removeMember(playerName: String) {
        synchronized(this) {
            val cleanName = members.find { it.equals(playerName.noControlCodes, ignoreCase = true) } ?: return
            markOnline(cleanName)
            if (cleanName.equals(partyLeader, ignoreCase = true)) partyLeader = null
            members.remove(cleanName)
            memberColors.remove(cleanName)
            if (members.isEmpty()) {
                disband()
            }
        }
    }

    fun disband() {
        synchronized(this) {
            members.clear()
            memberColors.clear()
            offlineMembers.clear()
            partyLeader = null
            isInParty = false
        }
    }

    fun markOffline(playerName: String) {
        synchronized(this) {
            offlineMembers.add(playerName.noControlCodes.lowercase())
        }
    }

    fun markOnline(playerName: String) {
        synchronized(this) {
            offlineMembers.remove(playerName.noControlCodes.lowercase())
        }
    }

    fun isOffline(playerName: String): Boolean =
        synchronized(this) {
            offlineMembers.contains(playerName.noControlCodes.lowercase())
        }

    fun findMember(partialName: String): String =
        synchronized(this) {
            members.find { it.equals(partialName, ignoreCase = true) }
                ?: members.singleOrNull { it.contains(partialName, ignoreCase = true) }
                ?: partialName
        }

    fun getMemberWithColor(cleanName: String): String =
        synchronized(this) {
            memberColors[cleanName] ?: "\u00a77$cleanName"
        }

    fun reset() {
        disband()
    }
}
