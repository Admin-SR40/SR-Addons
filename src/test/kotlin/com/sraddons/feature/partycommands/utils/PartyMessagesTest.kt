package com.sraddons.feature.partycommands.utils

import net.minecraft.network.chat.Component
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartyMessagesTest {
    @Test
    fun `only exact party commands from another player trigger a reply or cancellation`() {
        fun trigger(text: String) = PartyMessages.partyTrigger(text.noControlCodes.trim(), "Self")

        assertEquals("Alice" to "mod", trigger("§9Party §8> ♲ §b[MVP§d+§b] Alice§f: !mod"))
        assertEquals("Alex_2" to "cancel", trigger("Party > Alex_2: !cancel"))
        assertEquals("Alex" to "cancel", trigger("Party > Alex: !CaNCel"))
        assertEquals("Alice" to "mod", trigger("Party > Alice: !MOD"))
        assertEquals("Alice" to "mod", PartyMessages.partyTrigger("Party > Alice: A+MoD", "Self", "A+"))
        assertNull(PartyMessages.partyTrigger("Party > Alice: a+MOD", "Self", "A+"))
        assertNull(trigger("Party > ♲ [MVP++] self: !cancel"))
        assertNull(trigger("Guild > Alice: !cancel"))
        assertNull(trigger("Party > Alice: !modded"))
        assertNull(trigger("Party > Alice: type !cancel"))
        assertNull(trigger("Bob: Party > Alice: !cancel"))
        assertNull(trigger("Party > Alice: Party > Bob: !mod"))
    }

    @Test
    fun `party join recognizes possessives and both types of finder`() {
        assertEquals(
            "James",
            PartyMessages.joinedSelf
                .matchEntire("You have joined [VIP+] James' party!")
                ?.groupValues
                ?.get(1),
        )
        assertTrue(PartyMessages.joinedSelf.matches("You have joined Alex's party!"))
        assertTrue(PartyMessages.finderJoin.matches("Party Finder > Alex joined the dungeon group! (Archer Level 9)"))
        assertTrue(PartyMessages.finderJoin.matches("Party Finder > Alex joined the group! (Combat Level 60)"))
        assertTrue(PartyMessages.finderJoin.matches("Party Finder > Alex joined the kuudra group!"))
        assertFalse(PartyMessages.finderJoin.matches("Party Finder > Alex joined the group! unrelated"))
    }

    @Test
    fun `a list includes moderators and rejects incomplete or unrelated chat`() {
        val parser = PartyListParser()
        assertTrue(parser.accept(listOf("Party Members (4)")))
        assertTrue(parser.accept(listOf("Party Leader: [MVP+] Alice ●")))
        assertFalse(parser.accept(listOf("Guild > Alex: Party Members: Bob ●")))
        assertTrue(parser.accept(listOf("Party Moderators: [VIP] Bob §c●")))
        assertNull(parser.roster())
        assertFalse(parser.accept(listOf("Party Members: Eve ●", "Alex: anything")))
        assertFalse(parser.accept(listOf("Party Members: Alice ●")))
        assertTrue(parser.accept(listOf("Party Members: Eve ● [MVP++] Alex ● ")))
        val roster = requireNotNull(parser.roster())
        assertEquals("Alice", roster.leader)
        assertEquals(listOf("Alice", "Bob", "Eve", "Alex"), roster.members.map { it.name })
        assertEquals(listOf(false, true, false, false), roster.members.map { it.offline })
    }

    @Test
    fun `grouped replies preserve styled status dots and remove stale members`() {
        val packet =
            Component
                .literal("-----\nParty Members (2)\n\nParty Leader: [MVP+] Alice ")
                .append(Component.literal("●").withColor(0xFF5555))
                .append("\nParty Members: Alex ● \n-----")
        val parser = PartyListParser()
        assertTrue(parser.accept(PartyMessages.contentLines(PartyListHandler.withBulletColors(packet))))
        try {
            PartyUtils.addMember("Old")
            PartyUtils.replaceRoster(requireNotNull(parser.roster()))
            assertEquals(listOf("Alice", "Alex"), PartyUtils.getMembers())
            assertTrue(PartyUtils.isOffline("alice"))
            assertFalse(PartyUtils.isOffline("Alex"))
            PartyUtils.removeMember("ALICE")
            assertNull(PartyUtils.partyLeader)
            assertFalse(PartyUtils.isOffline("Alice"))
        } finally {
            PartyUtils.reset()
        }
    }

    @Test
    fun `not in party responses work with or without separators`() {
        for (reply in listOf("You are not currently in a party.", "You are not in a party.", "You are not in a party right now.")) {
            assertTrue(PartyMessages.notInParty.matches(PartyMessages.contentLines("-----\n$reply\n-----").single()))
        }
        assertFalse(PartyMessages.notInParty.matches("Alex: You are not in a party."))
    }
}
