package com.sraddons.feature.helper

import com.sraddons.util.GradientText
import com.sraddons.util.TitleUtil
import net.minecraft.network.chat.Component
import java.util.BitSet

internal enum class ReplacementStyle(
    val id: String,
    val render: (String) -> Component,
) {
    PLAIN("", { Component.literal(TitleUtil.parseColorCodes(it)) }),
    CYAN_BLUE("cyanToLightBlue", GradientText::cyanToLightBlue),
    GOLD_YELLOW("goldToYellow", GradientText::goldToYellow),
    AQUA_GREEN("aquaToGreen", GradientText::aquaToGreen),
    RED_ORANGE("redToOrange", GradientText::redToOrange),
    PURPLE_PINK("purpleToPink", GradientText::purpleToPink),
}

/** The command/file syntax applies a single gradient to the suffix after the first marker. */
internal data class ReplacementValue(
    val text: String,
    val prefix: String = "",
    val styleId: String = "",
) {
    val style get() = ReplacementStyle.entries.firstOrNull { it.id == styleId }

    fun encode(): String = if (styleId.isEmpty()) prefix + text else "$prefix:g:$styleId:$text"

    fun preview(): Component {
        if (styleId.isEmpty()) return Component.literal(TitleUtil.parseColorCodes(prefix + text + "&r"))
        return Component
            .literal(TitleUtil.parseColorCodes(prefix))
            .append(style?.render?.invoke(text) ?: Component.literal(text))
            .append(Component.literal("§r"))
    }

    companion object {
        fun parse(raw: String): ReplacementValue {
            val marker = raw.indexOf(":g:")
            if (marker < 0) return ReplacementValue(raw)
            val start = marker + 3
            val end = raw.indexOf(':', start)
            if (end <= start) return ReplacementValue(raw)
            return ReplacementValue(raw.substring(end + 1), raw.substring(0, marker), raw.substring(start, end))
        }
    }
}

internal data class TextReplacement(
    val source: String,
    val value: String,
) {
    fun matches(query: String) = source.contains(query, ignoreCase = true) || value.contains(query, ignoreCase = true)
}

/** Preserve insertion order for equal-length patterns and skip invalid legacy empty keys. */
internal class ReplacementPatterns(
    entries: List<Pair<String, String>>,
) {
    private val patterns = entries.filter { it.first.isNotEmpty() }.sortedByDescending { it.first.length }
    val minLength = patterns.lastOrNull()?.first?.length ?: Int.MAX_VALUE

    fun find(clean: String): List<Triple<Int, Int, String>> {
        val matches = mutableListOf<Triple<Int, Int, String>>()
        val occupied = BitSet(clean.length)
        for ((key, value) in patterns) {
            var searchFrom = 0
            while (true) {
                val idx = clean.indexOf(key, searchFrom)
                if (idx < 0) break
                val end = idx + key.length
                if (occupied.nextSetBit(idx) !in idx until end) {
                    matches.add(Triple(idx, end, value))
                    occupied.set(idx, end)
                }
                searchFrom = idx + 1
            }
        }
        matches.sortBy { it.first }
        return matches
    }
}
