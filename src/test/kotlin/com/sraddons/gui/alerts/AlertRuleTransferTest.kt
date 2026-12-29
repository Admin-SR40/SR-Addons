package com.sraddons.gui.alerts

import com.sraddons.config.AlertSound
import com.sraddons.config.ChatAlertRule
import com.sraddons.config.KeywordMatchMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AlertRuleTransferTest {
    private val first = ChatAlertRule(keyword = "一 | 二", subtitle = "&b就绪 | READY", cooldownTicks = 0, durationTicks = 1)
    private val second =
        first.copy(
            enabled = false,
            cooldownTicks = 37,
            durationTicks = 75,
            matchMode = KeywordMatchMode.EXACT,
            sound = AlertSound(id = "pack:alerts/ready", volume = 0, pitch = 150, plays = 4, intervalTicks = 20, showSubtitle = false),
        )
    private val rules = listOf(first, second)
    private val payload = AlertRuleTransfer.encode(rules)
    private val legacy =
        """
        {"format":"sraddons.alerts.v1","rules":[
          {"enabled":true,"keyword":"Boss","subtitle":"Go","cooldown":6,"matchMode":"CONTAINS"}
        ]}
        """.trimIndent()

    @Test
    fun `clipboard round trip preserves duplicate order literal separators and sound settings`() {
        assertTrue(payload.contains("sraddons.alerts.v2"))
        assertFalse(payload.contains("\"cooldown\""))
        assertEquals(rules, AlertRuleTransfer.decode(payload))
        assertFalse(payload.contains("alertSounds"))
    }

    @Test
    fun `v1 clipboard converts seconds and defaults missing duration to 20 ticks`() {
        val rule = AlertRuleTransfer.decode(legacy).single()
        assertEquals(20, rule.durationTicks)
        assertEquals(120, rule.cooldownTicks)
        val maximum = legacy.replace("\"cooldown\":6", "\"cooldown\":2147483647,\"durationTicks\":37")
        assertEquals(rule.copy(cooldownTicks = Int.MAX_VALUE, durationTicks = 37), AlertRuleTransfer.decode(maximum).single())
    }

    @Test
    fun `both formats reject mixed units and v2 requires both tick fields`() {
        val both = "\"cooldown\":6,\"cooldownTicks\":37"
        assertFails { AlertRuleTransfer.decode(legacy.replace("\"cooldown\":6", both)) }
        assertFails { AlertRuleTransfer.decode(payload.replace("\"cooldownTicks\":37", both)) }
        assertFails { AlertRuleTransfer.decode(payload.replace("\"cooldownTicks\"", "\"other\"")) }
        assertFails { AlertRuleTransfer.decode(payload.replace("\"durationTicks\"", "\"other\"")) }
    }

    @Test
    fun `cooldown must be a nonnegative integer in both formats`() {
        for (value in listOf("-1", "1.5", "2147483648", "\"20\"", "null")) {
            assertFails(value) { AlertRuleTransfer.decode(legacy.replace("\"cooldown\":6", "\"cooldown\":$value")) }
            assertFails(value) { AlertRuleTransfer.decode(payload.replace("\"cooldownTicks\":37", "\"cooldownTicks\":$value")) }
        }
    }

    @Test
    fun `explicit duration must be a positive integer in range`() {
        for (value in listOf("0", "-1", "1.5", "2147483648", "\"20\"", "null")) {
            val invalid = payload.replace("\"durationTicks\":75", "\"durationTicks\":$value")
            assertFails(value) { AlertRuleTransfer.decode(invalid) }
        }
    }

    @Test
    fun `bad values in a later rule reject the entire import`() {
        for ((from, to) in listOf(
            "EXACT" to "unknown",
            "false" to "\"false\"",
            "pack:alerts/ready" to "pack:invalid id",
            "\"plays\":4" to "\"plays\":5",
            "\"pitch\":150" to "\"pitch\":0",
            "\"intervalTicks\":20" to "\"intervalTicks\":1.5",
        )) {
            assertFails(from) { AlertRuleTransfer.decode(payload.replace(from, to)) }
        }
    }

    @Test
    fun `reject wrong formats empty rules and oversized clipboard`() {
        assertFails { AlertRuleTransfer.decode(payload.replace("alerts.v2", "alerts.v3")) }
        assertFails { AlertRuleTransfer.decode(payload + " true") }
        assertFails { AlertRuleTransfer.decode("""{"format":"sraddons.alerts.v1","rules":[]}""") }
        assertFails { AlertRuleTransfer.decode(" ".repeat(1_048_576) + payload) }
    }
}
