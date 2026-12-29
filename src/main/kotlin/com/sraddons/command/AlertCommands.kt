package com.sraddons.command

import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import com.sraddons.config.ChatAlertRule
import com.sraddons.config.SRConfig
import com.sraddons.gui.SRConfigGui
import com.sraddons.gui.rules.modeLabel
import com.sraddons.util.Constants
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.network.chat.Component

internal object AlertCommands {
    private val rules get() = SRConfig.settings.chatAlert.entries

    private fun message(
        key: String,
        vararg args: Any,
    ) = Component.translatable("sraddons.command.alert.$key", *args)

    fun node() =
        ClientCommands
            .literal("alert")
            .executes {
                SRConfigGui.openAlertRules()
                1
            }.then(
                ClientCommands.literal("add").then(
                    ClientCommands.argument("keyword", StringArgumentType.string()).then(
                        ClientCommands
                            .argument("subtitle", StringArgumentType.string())
                            .executes { add(it) }
                            .then(
                                ClientCommands
                                    .argument("cooldownTicks", IntegerArgumentType.integer(0))
                                    .executes { add(it, IntegerArgumentType.getInteger(it, "cooldownTicks")) }
                                    .then(
                                        ClientCommands.argument("durationTicks", IntegerArgumentType.integer(1)).executes {
                                            add(
                                                it,
                                                IntegerArgumentType.getInteger(it, "cooldownTicks"),
                                                IntegerArgumentType.getInteger(it, "durationTicks"),
                                            )
                                        },
                                    ),
                            ),
                    ),
                ),
            ).then(
                ClientCommands.literal("remove").then(
                    ClientCommands
                        .argument("keyword", StringArgumentType.string())
                        .suggests { _, builder ->
                            rules.distinctBy { it.keyword.lowercase() }.forEach {
                                builder.suggest(StringArgumentType.escapeIfRequired(it.keyword))
                            }
                            builder.buildFuture()
                        }.executes { ctx ->
                            val keyword = StringArgumentType.getString(ctx, "keyword").trim()
                            val remaining = rules.filterNot { it.keyword.equals(keyword, ignoreCase = true) }
                            if (remaining.size == rules.size) {
                                ctx.source.sendError(message("not_found", keyword))
                                0
                            } else {
                                save(ctx.source, remaining, message("removed", keyword))
                            }
                        },
                ),
            ).then(ClientCommands.literal("clear").executes { save(it.source, emptyList(), message("cleared")) })
            .then(ClientCommands.literal("list").executes { list(it.source) })

    private fun add(
        ctx: CommandContext<FabricClientCommandSource>,
        cooldownTicks: Int = ChatAlertRule.DEFAULT_COOLDOWN_TICKS,
        durationTicks: Int = ChatAlertRule.DEFAULT_DURATION_TICKS,
    ): Int {
        val keyword = StringArgumentType.getString(ctx, "keyword").trim()
        val subtitle = StringArgumentType.getString(ctx, "subtitle").trim()
        if (keyword.isEmpty() || subtitle.isEmpty()) {
            ctx.source.sendError(message("empty"))
            return 0
        }
        val rule = ChatAlertRule(keyword = keyword, subtitle = subtitle, cooldownTicks = cooldownTicks, durationTicks = durationTicks)
        return save(ctx.source, rules + rule, message("added", keyword, subtitle, cooldownTicks, durationTicks))
    }

    private fun list(source: FabricClientCommandSource): Int {
        source.sendFeedback(Constants.makePrefix().copy().append(message("list_count", rules.size)))
        rules.forEachIndexed { i, rule ->
            val state = Component.translatable(if (rule.enabled) "sraddons.rules.on" else "sraddons.rules.off")
            source.sendFeedback(
                message(
                    "list_entry",
                    i + 1,
                    rule.keyword,
                    rule.subtitle,
                    rule.cooldownTicks,
                    rule.durationTicks,
                    modeLabel(rule.matchMode),
                    state,
                ),
            )
        }
        return 1
    }

    private fun save(
        source: FabricClientCommandSource,
        next: List<ChatAlertRule>,
        feedback: Component,
    ): Int {
        if (!SRConfig.saveAlertRules(next)) {
            source.sendError(Component.translatable("sraddons.rules.save_error"))
            return 0
        }
        source.sendFeedback(Constants.makePrefix().copy().append(feedback))
        return 1
    }
}
