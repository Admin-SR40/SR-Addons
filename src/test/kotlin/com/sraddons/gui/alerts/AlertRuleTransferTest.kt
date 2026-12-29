package com.sraddons.gui.alerts

import com.sraddons.config.AlertSound
import com.sraddons.config.ChatAlertRule
import com.sraddons.config.KeywordMatchMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse

class AlertRuleTransferTest {
    private val first = ChatAlertRule(keyword = "一 | 二", subtitle = "&b就绪 | READY", cooldown = 0)
    private val second =
        first.copy(
            enabled = false,
            matchMode = KeywordMatchMode.EXACT,
            sound = AlertSound(id = "pack:alerts/ready", volume = 0, pitch = 150, plays = 4, intervalTicks = 20, showSubtitle = false),
        )
    private val rules = listOf(first, second)
    private val payload = AlertRuleTransfer.encode(rules)

    @Test
    fun `clipboard round trip preserves duplicate order literal separators and sound settings`() {
        assertEquals(rules, AlertRuleTransfer.decode(payload))
        assertFalse(payload.contains("alertSounds"))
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
            "\"cooldown\":0" to "\"cooldown\":-1",
        )) {
            assertFails(from) { AlertRuleTransfer.decode(payload.replace(from, to)) }
        }
    }

    @Test
    fun `reject wrong formats empty rules and oversized clipboard`() {
        assertFails { AlertRuleTransfer.decode(payload.replace("alerts.v1", "alerts.v2")) }
        assertFails { AlertRuleTransfer.decode(payload + " true") }
        assertFails { AlertRuleTransfer.decode("""{"format":"sraddons.alerts.v1","rules":[]}""") }
        assertFails { AlertRuleTransfer.decode(" ".repeat(1_048_576) + payload) }
    }
}
