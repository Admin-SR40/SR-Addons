package com.sraddons.feature.helper

import com.sraddons.config.AlertSound
import com.sraddons.config.AlertSoundsConfig
import com.sraddons.config.SRConfig
import com.sraddons.util.GsonProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AlertSoundsConfigTest {
    @Test
    fun `old configs keep their keyword rules and original sound`() {
        val legacy = """{"chatAlert":{"enabled":true,"entries":["Boss | Go | 5 | yes | yes"]},"pingAlert":{"playSound":false}}"""
        val settings = GsonProvider.PLAIN.fromJson(legacy, SRConfig.SRConfigData::class.java)
        assertEquals(listOf("Boss | Go | 5 | yes | yes"), settings.chatAlert.entries)
        assertTrue(settings.chatAlert.playSound)
        assertFalse(settings.pingAlert.playSound)
        assertFalse(settings.alertSounds.enabled)
        assertEquals(AlertSound(), settings.alertSounds.resolve(settings.alertSounds.keyword("boss")))
    }

    @Test
    fun `master toggle restores default behavior without deleting choices`() {
        val selected = AlertSound("minecraft:block.bell.use", volume = 35, pitch = 120, plays = 2, showSubtitle = false)
        val config = AlertSoundsConfig(enabled = true, ragCast = selected, keywords = mutableMapOf("boss" to selected))
        assertEquals(selected, config.resolve(config.keyword(" Boss ")))
        assertEquals(AlertSound(), config.resolve(config.keyword("Other")))
        assertEquals(AlertSound(), config.resolve(config.ragCancel))
        config.enabled = false
        assertEquals(AlertSound(), config.resolve(config.keyword("boss")))
        assertEquals(AlertSound(), config.resolve(config.ragCast))
        val saved = GsonProvider.PLAIN.fromJson(GsonProvider.PLAIN.toJson(config), AlertSoundsConfig::class.java)
        saved.enabled = true
        assertEquals(selected, saved.resolve(saved.ragCast))
        assertEquals(selected, saved.resolve(saved.keyword("BOSS")))
    }

    @Test
    fun `pruning removes deleted keywords while retaining edited and reordered rules`() {
        val config = AlertSoundsConfig()
        val mute = AlertSound(volume = 0)
        config.keywords.putAll(mapOf("old" to mute, "boss" to mute, "coin" to AlertSound()))
        config.retainKeywords(listOf("Coin | coin", "Boss | new title | 1 | no | yes"))
        assertEquals(mapOf("boss" to mute), config.keywords)
    }

    @Test
    fun `manual config edits cannot queue unbounded playback`() {
        val loud = AlertSound(volume = 150, pitch = 500, plays = Int.MAX_VALUE, intervalTicks = 999)
        assertEquals(AlertSound(volume = 100, pitch = 200, plays = 4, intervalTicks = 20), loud.bounded())
        val muted = AlertSound(volume = -1, pitch = -5, plays = -3, intervalTicks = 0)
        assertEquals(AlertSound(volume = 0, pitch = 50, plays = 1, intervalTicks = 1), muted.bounded())
    }
}
