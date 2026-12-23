package com.sraddons.feature.partycommands.commands

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.ParseResults
import com.mojang.brigadier.StringReader
import com.mojang.brigadier.suggestion.Suggestion
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.tree.CommandNode
import com.mojang.brigadier.tree.LiteralCommandNode
import java.util.concurrent.CompletableFuture

/** Only registered literal words are case-insensitive. Preserve the prefix, player names and free text verbatim. */
internal fun <S> CommandDispatcher<S>.parsePartyCommand(
    input: String,
    prefixLength: Int,
    source: S,
): ParseResults<S> {
    val normalized = StringBuilder(input)
    var parent: CommandNode<S> = root
    var start = prefixLength
    while (start < input.length) {
        val end = input.indexOf(' ', start).let { if (it == -1) input.length else it }
        val child = parent.getChild(input.substring(start, end).lowercase())
        if (child !is LiteralCommandNode || child.literal.length != end - start) break
        normalized.replace(start, end, child.literal)
        parent = child
        start = end + 1
    }

    val reader = StringReader(normalized.toString())
    reader.cursor = prefixLength
    return parse(reader, source)
}

/** Vanilla shows an inline completion only if it starts with the exact text already typed. */
internal fun <S> CommandDispatcher<S>.partyCompletions(
    parse: ParseResults<S>,
    input: String,
    cursor: Int,
): CompletableFuture<Suggestions> {
    val parent = parse.context.findSuggestionContext(cursor).parent
    return getCompletionSuggestions(parse, cursor).thenApply { suggestions ->
        val list =
            suggestions.list.map { suggestion ->
                val word = suggestion.text
                val typed = suggestion.range.get(input)
                if (parent.getChild(word) !is LiteralCommandNode ||
                    word.startsWith(typed) ||
                    !word.startsWith(typed, ignoreCase = true)
                ) {
                    return@map suggestion
                }
                val text = if (typed == typed.uppercase()) word.uppercase() else typed + word.substring(typed.length)
                Suggestion(suggestion.range, text, suggestion.tooltip)
            }
        Suggestions(suggestions.range, list)
    }
}
