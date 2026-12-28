package com.sraddons.feature.partycommands.utils

import net.minecraft.locale.Language
import net.minecraft.network.chat.FormattedText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CountdownTest {
    private val start = 3_987_654_321L
    private val second = 1_000_000_000L

    @Test
    fun `countdown starts use the bundled translations with label before duration`() {
        fun start(
            time: String,
            label: String = "Custom",
        ): String? {
            val seconds = requireNotNull(CountdownManager.parseTime(time))
            val countdown = CountdownManager.Countdown(seconds, label, cancelHintPending = false)
            return partyChatCommand(countdown.partyStartMessage())
        }

        val original = Language.getInstance()
        try {
            Language.inject(BundledLanguage("en_us"))
            assertEquals("pc Countdown - Custom - Started: 1m", start("1m"))
            assertEquals("pc Countdown - Custom - Started: 10m", start("10m"))
            assertEquals("pc Countdown - Custom - Started: 1m 30s", start("1M30S"))
            assertEquals("pc Queued for F7 - entering in 30s", start("30", "F7"))
            Language.inject(BundledLanguage("zh_cn"))
            assertEquals("pc 倒计时 - Custom - 已开始: 1m", start("1m"))
            assertEquals("pc 倒计时 - Custom - 已开始: 10m", start("10m"))
            assertEquals("pc 已排队 M7 - 将在 30s 后进入", start("30", "M7"))
            Language.inject(Language.DEFAULT_INSTANCE)
            assertNull(start("1m"))
        } finally {
            Language.inject(original)
        }
    }

    @Test
    fun `untranslated party messages never reach the send queue`() {
        assertNull(partyChatCommand("sraddons.pc.countdown.started.party"))
        assertNull(partyChatCommand("CMD >> §bsraddons.pc.label.cd§7: 10m"))
        assertNull(partyChatCommand("sraddons.chat.autoreply.mod"))
        assertNull(partyChatCommand("§a "))
        assertEquals("pc Countdown - Custom - 30s remaining", partyChatCommand("Countdown - Custom - §a30s remaining"))
    }

    private class BundledLanguage(
        locale: String,
    ) : Language() {
        private val translations = mutableMapOf<String, String>()

        init {
            val stream = requireNotNull(javaClass.getResourceAsStream("/assets/sraddons/lang/$locale.json"))
            stream.use { loadFromJson(it) { key, value -> translations[key] = value } }
        }

        override fun getOrDefault(
            key: String,
            fallback: String,
        ): String = translations[key] ?: fallback

        override fun has(key: String): Boolean = key in translations

        override fun isDefaultRightToLeft(): Boolean = false

        override fun getVisualOrder(text: FormattedText) = DEFAULT_INSTANCE.getVisualOrder(text)
    }

    @Test
    fun `one second queue cannot fire early or twice`() {
        val countdown = CountdownManager.Countdown(1, "F7", cancelHintPending = true, startedNanos = start)
        assertFalse(countdown.advance(start + second - 1))
        assertEquals(1, countdown.remainingSeconds)
        assertTrue(countdown.advance(start + second))
        assertEquals(0, countdown.remainingSeconds)
        assertFalse(countdown.advance(start + 2 * second))
        assertFalse(countdown.takeCancelHint(start + 2 * second))
    }

    @Test
    fun `delayed ticks skip missed reminders without shifting the deadline`() {
        val countdown = CountdownManager.Countdown(10, "M7", cancelHintPending = false, startedNanos = start)
        assertTrue(countdown.advance(start + 7 * second + second / 2))
        assertEquals(3, countdown.remainingSeconds)
        assertFalse(countdown.advance(start + 8 * second - 1))
        assertFalse(countdown.takeCancelHint(start + 8 * second))
        assertTrue(countdown.advance(start + 12 * second))
        assertEquals(0, countdown.remainingSeconds)
    }

    @Test
    fun `a replacement queue uses its own cancel hint delay and sends only once`() {
        val replacement = CountdownManager.Countdown(3, "T5", cancelHintPending = true, startedNanos = start + second / 4)
        assertFalse(replacement.takeCancelHint(start + second / 2))
        assertTrue(replacement.takeCancelHint(start + 3 * second / 4))
        assertFalse(replacement.takeCancelHint(start + second))
    }
}
