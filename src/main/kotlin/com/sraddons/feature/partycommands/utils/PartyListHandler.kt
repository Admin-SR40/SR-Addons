package com.sraddons.feature.partycommands.utils

import com.sraddons.config.SRConfig
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import java.util.Optional

object PartyListHandler {
    private enum class Request { MANUAL, SILENT }

    private var request: Request? = null
    private var parser = PartyListParser()
    private var waitTicks = 0
    private var hideTrailer = false
    private val rankPattern = Regex("^(\\[.+?])?\\s*(.+?)$")

    fun startWaiting() {
        reset()
        request = Request.MANUAL
    }

    fun startAutoWaiting() {
        reset()
        request = Request.SILENT
    }

    fun reset() {
        parser = PartyListParser()
        request = null
        waitTicks = 0
        hideTrailer = false
    }

    fun onTick() {
        if (request == null && !parser.started && !hideTrailer) return
        waitTicks++
        if (waitTicks > 40) {
            if (request == Request.MANUAL) {
                modMessage(
                    formatResponse(
                        Component.translatable("sraddons.pc.party_list.title"),
                        Component.translatable("sraddons.pc.party_list.timeout").withColor(0xFF5555),
                    ),
                )
            }
            reset()
        }
    }

    fun handleMessage(message: Component): Boolean {
        val text = message.string
        if (text.isBlank()) return parser.started && request != null
        if (PartyMessages.separator.matches(text.noControlCodes)) {
            val hide = hideTrailer || request != null || SRConfig.settings.general.removeSeparator
            hideTrailer = false
            return hide
        }

        // Track a manually issued /p list too, without suppressing its vanilla output.
        hideTrailer = false
        if (!parser.started && "Party Members" !in text && "not " !in text) return false
        val styled = if ('●' in text) withBulletColors(message) else text
        val lines = PartyMessages.contentLines(styled)
        val pending = request
        if (lines.size == 1 && PartyMessages.notInParty.matches(lines.single().noControlCodes)) {
            PartyUtils.disband()
            if (pending == Request.MANUAL) {
                modMessage(
                    formatResponse(
                        Component.translatable("sraddons.pc.party_list.title"),
                        Component.translatable("sraddons.pc.party_list.not_in_party").withColor(0xFF5555),
                    ),
                )
            }
        } else {
            if (!parser.accept(lines)) return false
            val roster = parser.roster() ?: return pending != null
            PartyUtils.replaceRoster(roster)
            if (pending == Request.MANUAL) {
                val leader = roster.members.first { it.name == roster.leader }
                displayResult(formatMember(leader.display), roster.members.map { formatMember(it.display) })
            }
        }
        reset()
        hideTrailer = pending != null && !PartyMessages.separator.matches(text.noControlCodes.trim().substringAfterLast('\n'))
        return pending != null
    }

    // Component.string drops the color of the status dots. Carry it over only for red (offline) dots.
    internal fun withBulletColors(message: Component): String =
        buildString {
            message.visit<Unit>({ style, text ->
                val red = style.color?.value == 0xFF5555
                append(if (red) text.replace("●", "§c●") else text)
                Optional.empty()
            }, Style.EMPTY)
        }

    private fun formatMember(text: String): String {
        val cleaned = text.removePrefix("♲ ")
        val match = rankPattern.find(cleaned) ?: return "\u00a77$cleaned"
        val rank = match.groupValues[1]
        val name = match.groupValues[2]
        val nameColor =
            when {
                rank.contains("YOUTUBE") || rank.contains("ADMIN") -> "\u00a7c"
                rank.contains("MVP++") -> "\u00a76"
                rank.contains("MVP+") || rank.contains("MVP") -> "\u00a7b"
                rank.contains("VIP+") || rank.contains("VIP") -> "\u00a7a"
                else -> "\u00a77"
            }
        return "$nameColor$name"
    }

    private fun displayResult(
        leader: String?,
        members: List<String>,
    ) {
        val mc =
            net.minecraft.client.Minecraft
                .getInstance()
        val myName = mc.player?.name?.string ?: ""
        val isLeader = leader?.noControlCodes == myName

        modMessage(Component.literal("§b§l").append(Component.translatable("sraddons.pc.party_list.title")))

        if (leader != null) {
            val leaderClean = leader.noControlCodes
            val isLeaderOffline = PartyUtils.isOffline(leaderClean)
            val offlineText = Component.translatable("sraddons.pc.party_list.offline").withColor(0xFF5555)
            val displayLeader = if (isLeaderOffline) "$leader §c(${offlineText.string})" else leader
            rawMessage(
                Component
                    .literal("§e§l")
                    .append(Component.translatable("sraddons.pc.party_list.leader"))
                    .append(Component.literal(":")),
            )
            rawMessage(Component.literal(" §7- $displayLeader"))
        } else {
            rawMessage(
                Component
                    .literal("§e§l")
                    .append(Component.translatable("sraddons.pc.party_list.leader"))
                    .append(Component.literal(": §7"))
                    .append(Component.translatable("sraddons.pc.party_list.unknown")),
            )
        }

        val otherMembers =
            members
                .filter {
                    val memberClean = it.noControlCodes
                    val isLdr = leader != null && memberClean.equals(leader.noControlCodes, ignoreCase = true)
                    val isSelf = memberClean.equals(myName, ignoreCase = true)
                    !isLdr && !isSelf
                }.toMutableList()

        if (!isLeader && myName.isNotEmpty()) {
            otherMembers.addFirst("§d${Component.translatable("sraddons.pc.party_list.you").string}")
        }

        val totalMembers = otherMembers.size
        val onlineMembers =
            otherMembers.count { member ->
                val memberClean = member.noControlCodes
                memberClean == myName || !PartyUtils.isOffline(memberClean)
            }
        val offlineMembers = totalMembers - onlineMembers

        val membersCountStr =
            if (offlineMembers > 0) {
                "§7(§a$onlineMembers§7/§f$totalMembers§7)"
            } else {
                "§7(§f$totalMembers§7)"
            }
        rawMessage(
            Component
                .literal("§e§l")
                .append(Component.translatable("sraddons.pc.party_list.members"))
                .append(Component.literal(" $membersCountStr:")),
        )

        if (otherMembers.isEmpty()) {
            rawMessage(Component.literal(" §7- §c").append(Component.translatable("sraddons.pc.party_list.none")))
        } else {
            for (member in otherMembers) {
                val memberClean = member.noControlCodes
                val isOffline = PartyUtils.isOffline(memberClean) && memberClean != myName
                val offlineText = Component.translatable("sraddons.pc.party_list.offline").string
                val displayMember = if (isOffline) "$member §c($offlineText)" else member
                rawMessage(Component.literal(" §7- $displayMember"))
            }
        }
    }
}
