package com.sraddons.feature.keyprofiles

import com.mojang.brigadier.arguments.StringArgumentType
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.network.chat.Component

internal object ProfileCommands {
    private fun result(
        source: FabricClientCommandSource,
        success: Boolean,
    ): Int {
        if (!success) return 0
        val profiles = KeyProfileClient.profiles() ?: return 0
        source.sendFeedback(profileText("active", profiles.active))
        return 1
    }

    fun node() =
        ClientCommands
            .literal("keybind")
            .executes {
                KeyProfileClient.requestOpen()
                1
            }.then(
                ClientCommands.literal("list").executes { ctx ->
                    val profiles = KeyProfileClient.profiles() ?: return@executes 0
                    ctx.source.sendFeedback(Component.literal(profiles.names.joinToString("   ")))
                    result(ctx.source, true)
                },
            ).then(
                ClientCommands.literal("save").then(
                    ClientCommands.argument("name", StringArgumentType.greedyString()).executes { ctx ->
                        val name = StringArgumentType.getString(ctx, "name")
                        result(ctx.source, KeyProfileClient.copy(name))
                    },
                ),
            ).then(
                ClientCommands.literal("switch").then(
                    ClientCommands
                        .argument("name", StringArgumentType.greedyString())
                        .suggests { _, builder ->
                            KeyProfileClient
                                .profiles()
                                ?.names
                                ?.filter { it.startsWith(builder.remaining, ignoreCase = true) }
                                ?.forEach { builder.suggest(it) }
                            builder.buildFuture()
                        }.executes { ctx ->
                            result(ctx.source, KeyProfileClient.switch(StringArgumentType.getString(ctx, "name")))
                        },
                ),
            ).then(ClientCommands.literal("next").executes { result(it.source, KeyProfileClient.cycle(1)) })
            .then(ClientCommands.literal("previous").executes { result(it.source, KeyProfileClient.cycle(-1)) })
}
