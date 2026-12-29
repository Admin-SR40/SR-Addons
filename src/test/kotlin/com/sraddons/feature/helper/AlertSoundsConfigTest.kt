package com.sraddons.feature.helper

import com.sraddons.config.AlertSound
import com.sraddons.config.AlertSoundsConfig
import com.sraddons.config.ChatAlertRule
import com.sraddons.config.SRConfig
import com.sraddons.util.GsonProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class AlertSoundsConfigTest {
    @Test
    fun `master toggle restores default behavior without deleting choices`() {
        val selected = AlertSound("minecraft:block.bell.use", volume = 35, pitch = 120, plays = 2, showSubtitle = false)
        val config = AlertSoundsConfig(enabled = true, ragCast = selected)
        val rule = ChatAlertRule(keyword = "Boss", subtitle = "Go", sound = selected)
        assertEquals(selected, config.resolve(rule.sound))
        assertEquals(AlertSound(), config.resolve(null))
        assertEquals(AlertSound(), config.resolve(config.ragCancel))
        config.enabled = false
        assertEquals(AlertSound(), config.resolve(rule.sound))
        assertEquals(AlertSound(), config.resolve(config.ragCast))
        val data = SRConfig.SRConfigData(alertSounds = config, chatAlert = SRConfig.ChatAlertConfigData(entries = listOf(rule)))
        val saved = GsonProvider.PLAIN.fromJson(GsonProvider.PLAIN.toJson(data), SRConfig.SRConfigData::class.java)
        saved.alertSounds.enabled = true
        assertEquals(selected, saved.alertSounds.resolve(saved.alertSounds.ragCast))
        assertEquals(
            selected,
            saved.alertSounds.resolve(
                saved.chatAlert.entries
                    .single()
                    .sound,
            ),
        )
    }

    @Test
    fun `manual config edits cannot queue unbounded playback`() {
        val loud = AlertSound(volume = 150, pitch = 500, plays = Int.MAX_VALUE, intervalTicks = 999)
        assertEquals(AlertSound(volume = 100, pitch = 200, plays = 4, intervalTicks = 20), loud.bounded())
        val muted = AlertSound(volume = -1, pitch = -5, plays = -3, intervalTicks = 0)
        assertEquals(AlertSound(volume = 0, pitch = 50, plays = 1, intervalTicks = 1), muted.bounded())
    }
}
