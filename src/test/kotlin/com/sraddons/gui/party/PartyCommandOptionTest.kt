package com.sraddons.gui.party

import com.sraddons.feature.partycommands.utils.FloorData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PartyCommandOptionTest {
    private val aliases = mapOf("transfer" to listOf("pt"), "cd" to listOf("countdown"))
    private val options =
        partyCommandOptions(aliases) {
            if (it == "sraddons.gui.pc.toggle.transfer.desc") "转让队长" else ""
        }

    @Test
    fun `one switch per runtime command setting including all known queue floors`() {
        assertEquals(45, options.map { it.key }.toSet().size)
        assertEquals(options.size, options.distinctBy { it.key }.size)
        assertEquals(FloorData.INSTANCES.keys, options.filter { it.group.startsWith("queue.") }.map { it.key }.toSet())
        assertEquals(setOf("coinflip", "8ball", "dice", "boop", "random"), options.filter { it.group == "fun" }.map { it.key }.toSet())
    }

    @Test
    fun `search uses registered aliases actual subcommands and localized descriptions`() {
        fun find(term: String) = options.single { it.matches(term, "++") }.key
        for (query in listOf("!PT", "++pt", "transfer", "队长")) assertEquals("transfer", find(query))
        for (query in listOf("!cd", "countdown", "++Clear")) assertEquals("countdown", find(query))
        assertEquals("coinflip", find("!FuN cf"))
        assertEquals("8ball", find("fun 8BALL"))
        assertEquals("random", find("!fun random"))
    }

    @Test
    fun `bulk actions target only filtered commands and preserve unknown settings`() {
        val disabled = mutableSetOf("m1", "f4", "unknown")
        val selected = options.matchingCommands("queue.m", "m", "!", true, disabled)
        assertEquals(6, selected.size)
        selected.forEach { it.setEnabled(disabled, false) }
        assertTrue(options.matchingCommands("queue.m", "", "!", true, disabled).isEmpty())
        options.matchingCommands("queue.m", "", "!", false, disabled).forEach { it.setEnabled(disabled, true) }
        assertEquals(setOf("f4", "unknown"), disabled)
        assertTrue(options.matchingCommands("all", "missing", "!", false, disabled).isEmpty())
    }

    @Test
    fun `legacy eight ball keys share a switch and can both be cleared`() {
        val eightBall = options.single { it.key == "8ball" }
        for (legacy in listOf("8ball", "eightball")) {
            val disabled = mutableSetOf(legacy, "dice")
            assertFalse(eightBall.enabled(disabled))
            eightBall.setEnabled(disabled, true)
            assertTrue(eightBall.enabled(disabled))
            assertEquals(setOf("dice"), disabled)
            eightBall.setEnabled(disabled, false)
            assertEquals(setOf("8ball", "dice"), disabled)
        }
    }
}
