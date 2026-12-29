package com.sraddons.feature.helper

import net.minecraft.client.resources.language.FormattedBidiReorder
import net.minecraft.locale.Language
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextReplacementTest {
    private object TestLanguage : Language() {
        override fun getOrDefault(
            key: String,
            fallback: String,
        ): String = fallback

        override fun has(key: String) = false

        override fun isDefaultRightToLeft() = false

        override fun getVisualOrder(text: FormattedText) = FormattedBidiReorder.reorder(text, false)
    }

    @Test
    fun `existing expressions including prefixes and custom syntax round trip without trimming`() {
        val prefix = "&b[VIP] "
        val name = "Player: Name "
        for (style in ReplacementStyle.entries.drop(1)) {
            val raw = "$prefix:g:${style.id}:$name"
            val parsed = ReplacementValue.parse(raw)
            assertEquals(prefix, parsed.prefix)
            assertEquals(style, parsed.style)
            assertEquals(name, parsed.text)
            assertEquals(raw, parsed.encode())
        }
        for (raw in listOf("", "&aName && More", "   ", ":g:", ":g:custom:Text", "prefix:g:broken")) {
            assertEquals(raw, ReplacementValue.parse(raw).encode())
        }
    }

    @Test
    fun `longest wins ties use insertion order and literal matching remains case sensitive`() {
        val patterns = ReplacementPatterns(listOf("a" to "A", "ab" to "B", "bc" to "C", "." to "dot", "" to "invalid"))
        assertEquals(listOf(Triple(0, 2, "B"), Triple(3, 4, "dot"), Triple(4, 5, "A")), patterns.find("abc.aABC"))
        assertEquals(emptyList(), patterns.find(""))
        assertEquals(Int.MAX_VALUE, ReplacementPatterns(listOf("" to "invalid")).minLength)
        val rule = TextReplacement("Example", "One")
        assertTrue(rule.matches("EXAM"))
        assertTrue(rule.matches("one"))
        assertFalse(rule.matches("two"))
    }

    @Test
    fun `supplementary code points and surrounding styles survive replacement`() {
        val source = "🐺Boss🚀"
        val seq = FormattedCharSequence.forward(source, Style.EMPTY.withBold(true))
        val matches = ReplacementPatterns(listOf("Boss" to ":g:goldToYellow:Hi🔥")).find(source)
        // Use the same bidirectional reordering and sequence visitor as the client.
        val previous = Language.getInstance()
        val result =
            try {
                Language.inject(TestLanguage)
                TextReplacer.applyReplacements(seq, source, matches)
            } finally {
                Language.inject(previous)
            }
        val text = StringBuilder()
        val bold = mutableListOf<Boolean>()
        result.accept { _, style, point ->
            text.appendCodePoint(point)
            bold.add(style.isBold)
            true
        }
        assertEquals("🐺Hi🔥🚀", text.toString())
        assertEquals(listOf(true, false, false, false, true), bold)
        assertFalse(result.accept { _, _, _ -> false })
    }
}
