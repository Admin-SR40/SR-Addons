package com.sraddons.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MobLabelsTest {
    @Test
    fun `reads possessive slayer owner labels including names ending in s`() {
        assertEquals("Alpha_2", MobLabels.slayerOwner("Alpha_2's SLAYER BOSS"))
        assertEquals("Aegis", MobLabels.slayerOwner("Aegis' SLAYER BOSS"))
        assertEquals("Alpha_2", MobLabels.slayerOwner("§bAlpha_2§r’s §cSLAYER BOSS"))
    }

    @Test
    fun `supports legacy spawn labels without partial owner matches`() {
        assertEquals("Aegis", MobLabels.slayerOwner("☠ Spawned by: §bAegis "))
        assertNull(MobLabels.slayerOwner("SLAYER BOSS"))
        assertNull(MobLabels.slayerOwner("Aegis' SLAYER BOSS SLAIN!"))
        assertNull(MobLabels.slayerOwner("Spawned by: Alpha_2 joined"))
        assertNull(MobLabels.slayerOwner("Aegis' pet"))
    }

    @Test
    fun `recognizes starred names with a level or attribute prefix`() {
        assertTrue(MobLabels.isStarred("✯ Zombie Soldier"))
        assertTrue(MobLabels.isStarred("[Lv100] ✯ Healthy Zombie Soldier 10k/10k\uE010"))
        assertFalse(MobLabels.isStarred("[Lv100] Healthy Zombie Soldier 10k/10k❤"))
    }

    @Test
    fun `overload damage is not a starred mob`() {
        for (hit in listOf("✯23,456✯", "§c✯1.5M✯⚔", "✯1.25k✯", "✯12,345✯❤", "✯")) {
            assertFalse(MobLabels.isStarred(hit), hit)
        }
    }
}
