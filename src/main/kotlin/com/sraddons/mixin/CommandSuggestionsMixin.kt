package com.sraddons.mixin

import com.mojang.brigadier.ParseResults
import com.mojang.brigadier.suggestion.Suggestions
import com.sraddons.config.SRConfig
import com.sraddons.feature.partycommands.commands.Commands
import com.sraddons.feature.partycommands.commands.parsePartyCommand
import com.sraddons.feature.partycommands.commands.partyCompletions
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.CommandSuggestions
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.multiplayer.ClientSuggestionProvider
import net.minecraft.util.FormattedCharSequence
import org.spongepowered.asm.mixin.Final
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import java.util.concurrent.CompletableFuture

@Mixin(CommandSuggestions::class)
abstract class CommandSuggestionsMixin {
    @Shadow
    @JvmField
    var currentParse: ParseResults<ClientSuggestionProvider>? = null

    @Shadow
    @Final
    @JvmField
    var input: EditBox? = null

    @Shadow
    @JvmField
    var keepSuggestions: Boolean = false

    @Shadow
    @JvmField
    var pendingSuggestions: CompletableFuture<Suggestions>? = null

    @Shadow
    @JvmField
    var suggestions: CommandSuggestions.SuggestionsList? = null

    @Shadow
    @JvmField
    var allowSuggestions: Boolean = false

    @Shadow
    @JvmField
    var commandUsage: List<FormattedCharSequence>? = null

    @Shadow
    protected abstract fun showSuggestions(bl: Boolean)

    @Shadow
    private fun updateUsageInfo(
        parse: ParseResults<ClientSuggestionProvider>,
        suggestions: Suggestions?,
    ) {}

    @Inject(method = ["updateCommandInfo"], at = [At("HEAD")], cancellable = true, require = 1)
    private fun onUpdateCommandInfo(ci: CallbackInfo) {
        val editBox = input ?: return
        val value = editBox.value
        val prefix = SRConfig.activePartyPrefix() ?: return
        val length = prefix.length

        if (!value.startsWith(prefix)) return

        if (!keepSuggestions) {
            editBox.setSuggestion(null)
            suggestions = null
        }

        val player = Minecraft.getInstance().player ?: return
        val dispatcher = Commands.dispatcher
        val raw = dispatcher.parsePartyCommand(value, length, player.connection.suggestionsProvider)

        @Suppress("UNCHECKED_CAST")
        val parse = raw as ParseResults<ClientSuggestionProvider>
        currentParse = parse

        val cursor = editBox.cursorPosition
        if (cursor >= length && (suggestions == null || !keepSuggestions)) {
            pendingSuggestions = dispatcher.partyCompletions(raw, value, cursor)
            if (pendingSuggestions?.isDone == true && allowSuggestions) {
                showSuggestions(false)
            }
        }

        if (parse.exceptions.isNotEmpty()) {
            updateUsageInfo(parse, pendingSuggestions?.getNow(null))
        } else {
            (commandUsage as? MutableList<*>)?.clear()
        }

        ci.cancel()
    }
}
