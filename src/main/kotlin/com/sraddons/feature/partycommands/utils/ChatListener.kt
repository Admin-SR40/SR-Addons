package com.sraddons.feature.partycommands.utils

import com.sraddons.config.SRConfig
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.network.chat.Component

object ChatListener {
    // ── Regex constants ──────────────────────────────────────────────
    private const val RN = PartyMessages.PLAYER

    // ── Party join / leave ───────────────────────────────────────────
    private val invitedPattern = Regex("^$RN invited $RN to the party! They have 60 seconds to accept\\.\$")
    private val joinedPartyPattern = Regex("^$RN joined the party\\.\$")
    private val partyingWithPattern = Regex("^You'll be partying with: (.+)\$")
    private val leftPartyPattern = Regex("^$RN has left the party\\.\$")
    private val leftSelfPattern = Regex("^You left the party\\.\$")

    // ── Disband ──────────────────────────────────────────────────────
    private val disbandByPattern = Regex("^$RN has disbanded the party!\$")
    private val disbandEmptyPattern = Regex("^The party was disbanded because all invites expired and the party was empty\\.\$")
    private val disbandLeaderOfflinePattern = Regex("^The party was disbanded because the party leader disconnected\\.\$")

    // ── Transfer / Promote ───────────────────────────────────────────
    private val transferByPattern = Regex("^The party was transferred to $RN by ${RN}\$")
    private val transferLeavePattern = Regex("^The party was transferred to $RN because $RN left\$")
    private val promotedToLeaderPattern = Regex("^$RN has promoted $RN to Party Leader\$")
    private val promotedToModPattern = Regex("^$RN is now a Party Moderator\$")

    // ── Kick ─────────────────────────────────────────────────────────
    private val kickedPattern = Regex("^$RN has been removed from the party\\.\$")
    private val kickedSelfPattern = Regex("^You have been kicked from the party by ${RN}\\.?\$")
    private val kickedOfflinePattern = Regex("^Kicked $RN because they were offline\\.\$")
    private val kickedDisconnectedPattern = Regex("^$RN was removed from your party because they disconnected\\.\$")

    // ── Disconnect / Reconnect ───────────────────────────────────────
    private val leaderDisconnectedPattern =
        Regex("^The party leader, $RN has disconnected, they have 5 minutes to rejoin before the party is disbanded\\.\$")
    private val leaderReconnectedPattern = Regex("^The party leader $RN has rejoined\\.\$")
    private val memberDisconnectedPattern =
        Regex("^$RN has disconnected, they have 5 minutes to rejoin before they are removed from the party\\.\$")
    private val memberReconnectedPattern = Regex("^$RN has rejoined\\.\$")

    // ── Party Finder ─────────────────────────────────────────────────
    private val pfQueuedPattern = Regex("^Party Finder > Your party has been queued in the (?:dungeon|party) finder!\$")
    private val pfRemovedPattern = Regex("^Party Finder > Your group has been removed from the party finder!\$")

    // ── Lobby join (triggers auto-update) ────────────────────────────
    private val joinedLobbyPattern = Regex("^$RN joined the lobby!\$")

    // ── Guild invite ─────────────────────────────────────────────────
    private val guildInvitePattern = Regex("^Invited (\\d+) to your party!\$")

    fun init() {
        ClientReceiveMessageEvents.GAME.register { message: Component, overlay: Boolean ->
            if (!overlay) handleMessage(message.string)
        }
    }

    // ══════════════════════════════════════════════════════════════════
    // Message dispatcher
    // ══════════════════════════════════════════════════════════════════
    private fun handleMessage(message: String) {
        val clean = message.noControlCodes.trim()

        // ── Join / Leave ─────────────────────────────────────────
        invitedPattern.find(clean)?.let { m ->
            val inviter = m.groupValues[1]
            val myName = mc.player?.name?.string ?: return
            if (!PartyUtils.isInParty) {
                PartyUtils.addMember(inviter)
                PartyUtils.partyLeader = inviter
                if (inviter.equals(myName, ignoreCase = true)) {
                    PartyUtils.addMember(myName)
                }
            } else {
                PartyUtils.addMember(inviter)
            }
            return
        }
        joinedPartyPattern.find(clean)?.let {
            PartyUtils.addMember(it.groupValues[1])
            return
        }
        PartyMessages.joinedSelf.matchEntire(clean)?.let {
            PartyUtils.disband()
            val leaderName = it.groupValues[1]
            PartyUtils.partyLeader = leaderName
            PartyUtils.addMember(leaderName)
            PartyUtils.addMember(mc.player?.name?.string ?: return)
            return
        }
        partyingWithPattern.find(clean)?.let { m ->
            m.groupValues[1].split(",").forEach { raw ->
                PartyUtils.addMember(raw)
            }
            return
        }
        leftPartyPattern.find(clean)?.let {
            PartyUtils.removeMember(it.groupValues[1])
            return
        }
        leftSelfPattern.find(clean)?.let {
            PartyUtils.disband()
            return
        }

        // ── Disband ──────────────────────────────────────────────
        disbandByPattern.find(clean)?.let {
            PartyUtils.disband()
            return
        }
        if (disbandEmptyPattern.containsMatchIn(clean) ||
            disbandLeaderOfflinePattern.containsMatchIn(clean) ||
            PartyMessages.notInParty.matches(clean)
        ) {
            PartyUtils.disband()
            return
        }

        // ── Transfer / Promote ───────────────────────────────────
        transferByPattern.find(clean)?.let { m ->
            val newLeader = m.groupValues[1]
            val oldLeader = m.groupValues[2]
            PartyUtils.partyLeader = newLeader
            PartyUtils.addMember(newLeader)
            PartyUtils.addMember(oldLeader)
            return
        }
        transferLeavePattern.find(clean)?.let { m ->
            val newLeader = m.groupValues[1]
            val leaver = m.groupValues[2]
            PartyUtils.partyLeader = newLeader
            PartyUtils.addMember(newLeader)
            PartyUtils.removeMember(leaver)
            return
        }
        promotedToLeaderPattern.find(clean)?.let { m ->
            val newLeader = m.groupValues[2]
            PartyUtils.partyLeader = newLeader
            PartyUtils.addMember(newLeader)
            return
        }
        promotedToModPattern.find(clean)?.let { m ->
            PartyUtils.addMember(m.groupValues[1])
            return
        }

        // ── Kick ─────────────────────────────────────────────────
        kickedPattern.find(clean)?.let {
            PartyUtils.removeMember(it.groupValues[1])
            return
        }
        kickedSelfPattern.find(clean)?.let {
            PartyUtils.disband()
            return
        }
        kickedOfflinePattern.find(clean)?.let {
            PartyUtils.removeMember(it.groupValues[1])
            return
        }
        kickedDisconnectedPattern.find(clean)?.let {
            PartyUtils.removeMember(it.groupValues[1])
            return
        }

        // ── Disconnect / Reconnect ───────────────────────────────
        leaderDisconnectedPattern.find(clean)?.let { m ->
            PartyUtils.markOffline(m.groupValues[1])
            PartyUtils.partyLeader = m.groupValues[1]
            return
        }
        leaderReconnectedPattern.find(clean)?.let { m ->
            PartyUtils.markOnline(m.groupValues[1])
            PartyUtils.partyLeader = m.groupValues[1]
            return
        }
        memberDisconnectedPattern.find(clean)?.let {
            PartyUtils.markOffline(it.groupValues[1])
            return
        }
        memberReconnectedPattern.find(clean)?.let {
            PartyUtils.markOnline(it.groupValues[1])
            return
        }

        // ── Party Finder ─────────────────────────────────────────
        pfQueuedPattern.find(clean)?.let {
            if (!PartyUtils.isInParty) {
                PartyUtils.isInParty = true
                AutoPartyListUpdater.refresh()
            }
            return
        }
        PartyMessages.finderJoin.matchEntire(clean)?.let {
            PartyUtils.addMember(it.groupValues[1])
            return
        }
        pfRemovedPattern.find(clean)?.let {
            // Party Finder removal — no state change needed
            return
        }

        // ── Lobby join → refresh party list ──────────────────────
        joinedLobbyPattern.find(clean)?.let { m ->
            val name = m.groupValues[1]
            val myName = mc.player?.name?.string
            if (myName != null && name.equals(myName, ignoreCase = true)) {
                AutoPartyListUpdater.refresh()
            }
            return
        }

        // ── Guild invite → refresh party list ────────────────────
        guildInvitePattern.find(clean)?.let {
            AutoPartyListUpdater.refresh()
            return
        }

        // ── Auto-reply & cancel ──────────────────────────────────
        if (!clean.startsWith("Party > ")) return
        val prefix = SRConfig.activePartyPrefix() ?: return
        val myName = mc.player?.name?.string ?: return
        val (sender, command) = PartyMessages.partyTrigger(clean, myName, prefix) ?: return
        when (command) {
            "cancel" -> CountdownManager.tryCancelFromPartyChat(sender)
            "mod" -> handleModCommand()
        }
    }

    private fun handleModCommand() {
        val settings = SRConfig.settings.partyCommands
        if (!settings.mod) return

        fun reply(
            delayMs: Int,
            key: String,
        ) {
            scheduleForConnection(delayMs.toLong()) {
                val current = SRConfig.settings.partyCommands
                if (current.enabled && current.mod) sendPartyChat(Component.translatable(key).string)
            }
        }
        reply(settings.autoReplyModDelayMs, "sraddons.chat.autoreply.mod")
        reply(settings.autoReplyGithubDelayMs, "sraddons.chat.autoreply.github")
    }
}
