package com.sraddons.feature.carry

import com.sraddons.render.MobLabels
import net.minecraft.world.entity.animal.wolf.Wolf
import net.minecraft.world.entity.monster.EnderMan
import net.minecraft.world.entity.monster.zombie.Zombie
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SlayerBossMatcherTest {
    @Test
    fun `recognizes Packmaster Soul without tier and legacy Sven with tier`() {
        assertEquals(Wolf::class.java, SlayerBossMatcher.bodyType("[Lv487] ♧ ☠ Packmaster Soul 28.4M/40M❤"))
        assertEquals(Wolf::class.java, SlayerBossMatcher.bodyType("§c☠ Sven Packmaster IV 2M/2M❤"))
        assertEquals("Names", MobLabels.slayerOwner("☠ §bNames’  §cSLAYER BOSS ✦"))
    }

    @Test
    fun `wolf summons sharing an owner are not bosses`() {
        for (name in listOf("Warrior Wolf", "Howling Wolf", "Ranger Wolf", "Explosive Wolf", "Sven Pup", "Alpha Chief")) {
            val label = "[Lv356]  ☠ $name 2.3M/4M❤"
            assertNull(SlayerBossMatcher.bodyType(label))
            assertTrue(SlayerBossMatcher.isSummon(label))
        }
        assertNull(SlayerBossMatcher.bodyType("☠ Primal Soul"))
        assertNull(SlayerBossMatcher.bodyType("Sven Packmaster Plushie"))
    }

    @Test
    fun `other boss tags select their own mob family`() {
        assertEquals(EnderMan::class.java, SlayerBossMatcher.bodyType("[Lv655] ☠ Voidgloom Seraph IV 94 Hits"))
        assertEquals(Zombie::class.java, SlayerBossMatcher.bodyType("[Lv377] ☠ Atoned Horror 4.1M/10M❤"))
    }

    @Test
    fun `allows stacked name and owner rows while ignoring adjacent stacks`() {
        assertTrue(SlayerBossMatcher.sameStack(0.02, -0.5, 0.02))
        assertTrue(SlayerBossMatcher.sameStack(0.0, 1.0, 0.0))
        assertFalse(SlayerBossMatcher.sameStack(0.3, 0.0, 0.0))
        assertFalse(SlayerBossMatcher.sameStack(0.0, 2.0, 0.0))
    }
}
