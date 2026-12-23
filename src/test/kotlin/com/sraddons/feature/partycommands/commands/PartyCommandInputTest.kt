package com.sraddons.feature.partycommands.commands

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.exceptions.CommandSyntaxException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PartyCommandInputTest {
    private val dispatcher = CommandDispatcher<Unit>()
    private var argument = ""

    init {
        val player =
            RequiredArgumentBuilder
                .argument<Unit, String>("player", StringArgumentType.word())
                .suggests { _, builder -> builder.suggest("PlayerOne").buildFuture() }
                .executes {
                    argument = StringArgumentType.getString(it, "player")
                    1
                }
        for (word in listOf("ping", "f7", "m7", "t5")) {
            dispatcher.register(LiteralArgumentBuilder.literal<Unit>(word).executes { 1 })
        }
        for (word in listOf("transfer", "pt")) {
            dispatcher.register(LiteralArgumentBuilder.literal<Unit>(word).then(player))
        }
        dispatcher.register(
            LiteralArgumentBuilder.literal<Unit>("fun").then(LiteralArgumentBuilder.literal<Unit>("boop").then(player)),
        )
        dispatcher.register(
            LiteralArgumentBuilder.literal<Unit>("note").then(
                RequiredArgumentBuilder
                    .argument<Unit, String>("text", StringArgumentType.greedyString())
                    .executes {
                        argument = StringArgumentType.getString(it, "text")
                        1
                    },
            ),
        )
    }

    private fun execute(
        input: String,
        prefix: String = "!",
    ) = dispatcher.execute(dispatcher.parsePartyCommand(input, prefix.length, Unit))

    private fun complete(
        input: String,
        prefix: String = "!",
    ): List<String> {
        val parse = dispatcher.parsePartyCommand(input, prefix.length, Unit)
        return dispatcher
            .partyCompletions(parse, input, input.length)
            .join()
            .list
            .map { it.apply(input) }
    }

    @Test
    fun `root literals and floor commands accept uppercase and mixed case`() {
        for (input in listOf("!PING", "!PiNg", "!ping", "!F7", "!M7", "!T5")) {
            assertEquals(1, execute(input))
        }
        assertFailsWith<CommandSyntaxException> { execute("!PINGOTHER") }
    }

    @Test
    fun `aliases and subcommands leave all arguments untouched`() {
        execute("!Pt AbC_123")
        assertEquals("AbC_123", argument)
        execute("SR:FuN BOoP KicK", "SR:")
        assertEquals("KicK", argument)
        execute("!NOTE PING  Fun BOOP A人")
        assertEquals("PING  Fun BOOP A人", argument)
    }

    @Test
    fun `suggestions retain typed casing and custom prefix offsets`() {
        assertEquals(listOf("!PING"), complete("!PI"))
        assertEquals(listOf("!PiNg"), complete("!PiN"))
        assertEquals(listOf("SR:FuN BOOP"), complete("SR:FuN BO", "SR:"))
        assertEquals(listOf("pping"), complete("ppi", "p"))
        assertEquals(listOf("!PT PlayerOne"), complete("!PT P"))
    }
}
