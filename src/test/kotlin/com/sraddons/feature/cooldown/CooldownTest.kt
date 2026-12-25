package com.sraddons.feature.cooldown

import com.sraddons.config.SRConfig
import com.sraddons.util.GsonProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CooldownTest {
    @Test
    fun `legacy settings enable buff display while preserving existing cooldown options`() {
        val json = """{"cooldown":{"enabled":true,"shading":false,"equippedMask":false}}"""
        val config = GsonProvider.PLAIN.fromJson(json, SRConfig.SRConfigData::class.java).cooldown
        assertTrue(config.enabled)
        assertFalse(config.shading)
        assertFalse(config.equippedMask)
        assertTrue(config.showBuffDuration)
        config.showBuffDuration = false
        val saved = GsonProvider.PLAIN.toJson(config)
        assertFalse(GsonProvider.PLAIN.fromJson(saved, SRConfig.CooldownConfigData::class.java).showBuffDuration)
    }

    @Test
    fun `all revive timers are opt in and independent of the worn mask setting`() {
        val legacy = """{"enabled":true,"equippedMask":false}"""
        val config = GsonProvider.PLAIN.fromJson(legacy, SRConfig.CooldownConfigData::class.java)
        assertFalse(config.showReviveTimers)
        config.showReviveTimers = true
        val restored = GsonProvider.PLAIN.fromJson(GsonProvider.PLAIN.toJson(config), SRConfig.CooldownConfigData::class.java)
        assertTrue(restored.showReviveTimers)
        assertFalse(restored.equippedMask)
    }

    @Test
    fun `revive HUD keeps each active revive exactly once after removing masks or switching pets`() {
        val timers = CooldownTimers()
        timers.start(Ability.PHOENIX, 0, 60_000)
        timers.start(Ability.SPIRIT, 0, 30_000)
        timers.start(Ability.BONZO, 0, 190_000)
        timers.start(Ability.SOS, 0, 10_000)

        fun displayed(
            now: Long,
            worn: Ability? = null,
            all: Boolean = true,
        ): List<Ability> =
            buildList {
                timers.forEachRevive(now, all, worn) { skill, _ -> add(skill) }
            }

        val allThree = listOf(Ability.BONZO, Ability.SPIRIT, Ability.PHOENIX)
        assertEquals(allThree, displayed(100))
        assertEquals(allThree, displayed(100, Ability.SPIRIT))
        assertEquals(listOf(Ability.SPIRIT), displayed(100, Ability.SPIRIT, all = false))
        assertTrue(displayed(100, all = false).isEmpty())
        assertEquals(listOf(Ability.BONZO, Ability.PHOENIX), displayed(30_000))
        assertEquals(listOf(Ability.BONZO), displayed(60_000))
        assertTrue(displayed(190_000).isEmpty())
        timers.reset()
        assertTrue(displayed(100).isEmpty())
    }

    @Test
    fun `swap preview checks both gyro skills but ignores buffs pending clicks and expired cooldowns`() {
        val timers = CooldownTimers()
        timers.expect(Ability.ICE_SPRAY, 0)
        timers.start(Ability.CELLS_ALIGNMENT, 0, 10_000)
        timers.start(Ability.TUBA, 0, 20_000)
        assertFalse(timers.itemOnCooldown(Ability.ICE_SPRAY, 100))
        assertTrue(timers.itemOnCooldown(Ability.GRAVITY_STORM, 9_999))
        assertFalse(timers.itemOnCooldown(Ability.GRAVITY_STORM, 10_000))
        timers.start(Ability.GRAVITY_STORM, 10_000, 30_000)
        assertTrue(timers.itemOnCooldown(Ability.GRAVITY_STORM, 10_001))
        assertTrue(timers.itemOnCooldown(Ability.TUBA, 19_999))
        assertEquals("10", timers.buffText(Ability.TUBA, 20_000))
        assertFalse(timers.itemOnCooldown(Ability.TUBA, 20_000))
        timers.reset()
        assertFalse(timers.itemOnCooldown(Ability.GRAVITY_STORM, 20_000))
    }

    @Test
    fun `Ragnarock power starts after channeling and expires independently of its cooldown`() {
        val timers = CooldownTimers()
        val axe = Ability.RAGNAROCK
        timers.start(axe, 0, 20_000)
        assertNull(timers.buffText(axe, 2_999))
        timers.startBuff(axe, 3_000)
        assertEquals("10", timers.buffText(axe, 3_000))
        assertEquals("3", timers.buffText(axe, 10_000))
        assertEquals("3.0", timers.buffText(axe, 10_001))
        assertEquals("2.9", timers.buffText(axe, 10_100))
        assertEquals("1.0", timers.buffText(axe, 12_000))
        assertEquals("0.1", timers.buffText(axe, 12_999))
        assertNull(timers.buffText(axe, 13_000))
        assertEquals(7L, timers.current(axe, 13_000)?.seconds(13_000))
    }

    @Test
    fun `Howl outlasts the cooldown and refreshes only on a fresh cast`() {
        val timers = CooldownTimers()
        val tuba = Ability.TUBA
        timers.expect(tuba, 0)
        assertNull(timers.buffText(tuba, 100))
        timers.start(tuba, 100, 20_000)
        timers.start(tuba, 900, 20_000)
        timers.expire(20_100)
        assertNull(timers.current(tuba, 20_100))
        assertFalse(timers.empty)
        assertEquals("10", timers.buffText(tuba, 20_100))
        timers.start(tuba, 21_100, 20_000)
        assertEquals("30", timers.buffText(tuba, 21_100))
        assertEquals("1", timers.buffText(tuba, 51_099))
        timers.expire(51_100)
        assertTrue(timers.empty)
        assertNull(timers.buffText(tuba, 51_100))
    }

    @Test
    fun `shortened cooldowns keep full buff durations and reset clears both`() {
        val timers = CooldownTimers()
        timers.start(Ability.TUBA, 0, 5_000)
        timers.start(Ability.RAGNAROCK, 0, 5_000)
        timers.startBuff(Ability.RAGNAROCK, 3_000)
        timers.expire(5_000)
        assertEquals("25", timers.buffText(Ability.TUBA, 5_000))
        assertEquals("8", timers.buffText(Ability.RAGNAROCK, 5_000))
        timers.reset()
        assertTrue(timers.empty)
        assertNull(timers.buffText(Ability.TUBA, 5_100))
        assertNull(timers.buffText(Ability.RAGNAROCK, 5_100))
        for (ability in Ability.entries) {
            if (ability == Ability.TUBA || ability == Ability.RAGNAROCK) continue
            timers.start(ability, 6_000, 10_000)
            assertNull(timers.buffText(ability, 6_000))
        }
    }

    @Test
    fun `only requested items are tracked including their upgraded forms`() {
        assertEquals(Ability.RAGNAROCK, Ability.primary("RAGNAROCK_AXE"))
        assertEquals(Ability.BONZO, Ability.primary("STARRED_BONZO_MASK"))
        assertEquals(Ability.SPIRIT, Ability.primary("STARRED_SPIRIT_MASK"))
        assertEquals(Ability.GRAVITY_STORM, Ability.primary("GYROKINETIC_WAND"))
        assertEquals(Ability.ICE_SPRAY, Ability.primary("ICE_SPRAY_WAND"))
        assertEquals(Ability.ICE_SPRAY, Ability.primary("STARRED_ICE_SPRAY_WAND"))
        assertNull(Ability.primary("WAND_OF_ATONEMENT"))
        assertNull(Ability.primary("ICE_SPRAY_WAND_SKIN"))
    }

    @Test
    fun `local mask messages match without triggering on quoted party chat`() {
        assertEquals(Ability.BONZO, Ability.fromChat("Your \uE068 Bonzo's Mask saved your life!"))
        assertEquals(Ability.BONZO, Ability.fromChat("Your Bonzo's Mask saved your life!"))
        val spirit = "Second Wind Activated! Your Spirit Mask saved your life!"
        assertEquals(Ability.SPIRIT, Ability.fromChat(spirit))
        assertNull(Ability.fromChat("Party > Alex: $spirit"))
        assertEquals(Ability.SPIRIT, Ability.fromChat("Second Wind Activated! Your \uE068 Spirit Mask saved your life!"))
        assertEquals(Ability.SPIRIT, Ability.primary("SPIRIT_MASK"))
        assertTrue(Ability.SPIRIT.isMask)
        assertTrue(Ability.BONZO.isMask)
        assertFalse(Ability.PHOENIX.isMask)
    }

    @Test
    fun `Rekindle is one 60 second timer shared across pet changes`() {
        val text = "Your Phoenix Pet saved you from certain death!"
        assertNull(Ability.fromChat("Party > P: $text"))
        val ability = requireNotNull(Ability.fromChat(text))
        assertEquals(Ability.PHOENIX, ability)
        val timers = CooldownTimers()
        timers.start(ability, 0, ability.baseSeconds * 1000L)
        timers.start(ability, 800, ability.baseSeconds * 1000L)
        assertEquals(59L, timers.current(ability, 1000)?.seconds(1000))
        assertNull(timers.current(ability, 60_000))
        assertEquals(ability, PetMenu.petAbility("""{"type":"PHOENIX","tier":"SPECIAL"}"""))
        assertNull(PetMenu.petAbility("""{"type":"GOLDEN_DRAGON","skin":"PHOENIX"}"""))
    }

    @Test
    fun `pet shortcuts stay visible after switching to a golden dragon`() {
        val skyblock = PetMenu.fromTitle("§8SkyBlock Menu")
        assertTrue(skyblock.isCandidate(30))
        assertFalse(skyblock.isCandidate(31))
        assertTrue(skyblock.showsRekindle("§aPets", false))
        assertFalse(skyblock.showsRekindle("Pet Items", false))
        val stats = PetMenu.fromTitle("Stats & Equipment")
        assertTrue(stats.isCandidate(47))
        assertFalse(stats.isCandidate(20))
        assertTrue(stats.showsRekindle("[Lvl 200] [273✦] Golden Dragon", false))
        assertFalse(stats.showsRekindle("Empty Pet Slot", false))
        assertFalse(PetMenu.fromTitle("Chest").isCandidate(30))
    }

    @Test
    fun `only actual phoenix entries on pet pages get the timer`() {
        for (title in listOf("Pets", "(1/4) Pets", "Pets (1/2)", "Pets: \"pho\"")) {
            val page = PetMenu.fromTitle(title)
            assertTrue(page.isCandidate(10))
            assertTrue(page.isCandidate(43))
            assertFalse(page.isCandidate(9))
            assertFalse(page.isCandidate(44))
            assertTrue(page.showsRekindle("✦ §7[Lvl 100] §cPhoenix", false))
            assertTrue(page.showsRekindle("[Lvl 100] [15✦] Phoenix", false))
            assertTrue(page.showsRekindle("Renamed", true))
            assertFalse(page.showsRekindle("[Lvl 100] Phoenix Companion", false))
            assertFalse(page.showsRekindle("[Lvl 200] [273✦] Golden Dragon", false))
        }
    }

    @Test
    fun `Howl and Deploy track cooldown instead of buff duration`() {
        val tuba = requireNotNull(Ability.primary("WEIRDER_TUBA"))
        val sos = requireNotNull(Ability.primary("SOS_FLARE"))
        assertEquals(20_000L, tuba.cooldownMillis(sequenceOf("Ⓞ Ability: Howl RIGHT CLICK", "for 30s.")))
        assertEquals(10_000L, sos.cooldownMillis(sequenceOf("Ability: Deploy RIGHT CLICK", "for 3m,")))
        assertEquals(9_000L, sos.cooldownMillis(sequenceOf("Ⓞ Ability: Deploy RIGHT CLICK", "Cooldown: 9s")))
        assertNull(Ability.primary("WEIRD_TUBA"))
        assertNull(Ability.primary("ALERT_FLARE"))
        assertEquals(tuba, Ability.fromActionBar("100❤ -135 Mana (Howl)"))
        assertEquals(sos, Ability.fromActionBar("-250 Mana (Deploy)"))
        assertEquals(sos, Ability.fromChat("Your previous SOS Flare was removed!"))
        assertNull(Ability.fromChat("Your flare disappeared because you were too far away!"))
        assertEquals(tuba, Ability.fromSound("minecraft:entity.wolf.death", 1f, 0.5f))
        assertEquals(sos, Ability.fromSound("minecraft:entity.firework_rocket.launch", 1f, 3f))
        assertNull(Ability.fromSound("minecraft:entity.firework_rocket.launch", 1f, 1f))
        assertNull(Ability.fromSound("hypixel_skyblock:mob.wolf_howl1", 1.4920635f, 1f))
    }

    @Test
    fun `distinguish gyro hands and reject unrelated effects`() {
        for (target in listOf("yourself", "1 other player", "4 other players")) {
            assertEquals(Ability.CELLS_ALIGNMENT, Ability.fromChat("You aligned $target!"))
        }
        assertNull(Ability.fromChat("Alex aligned you!"))
        assertEquals(Ability.GRAVITY_STORM, Ability.fromActionBar("100❤   -1,200 Mana (Gravity Storm)   20✎"))
        assertEquals(Ability.ICE_SPRAY, Ability.fromActionBar("-50 Mana (Ice Spray)"))
        assertNull(Ability.fromActionBar("Not enough mana!"))
        assertEquals(Ability.ICE_SPRAY, Ability.fromSound("minecraft:entity.ender_dragon.growl", 1f, 1f))
        val sound = "minecraft:entity.enderman.teleport"
        assertEquals(Ability.GRAVITY_STORM, Ability.fromSound(sound, 0.61904764f, 1f))
        assertNull(Ability.fromSound(sound, 1f, 1f))
        assertNull(Ability.fromSound(sound, 0.61904764f, 0.5f))
    }

    @Test
    fun `read each ability cooldown separately and respect dungeon level on bonzo`() {
        val gyro =
            sequenceOf(
                "§6Ability: Gravity Storm §e§lLEFT CLICK",
                "§8Cooldown: §a29s",
                "Ability: Cells Alignment RIGHT CLICK",
                "Cooldown: 8.5s",
            )
        assertEquals(29_000L, Ability.GRAVITY_STORM.cooldownMillis(gyro))
        assertEquals(8_500L, Ability.CELLS_ALIGNMENT.cooldownMillis(gyro))
        assertEquals(190_000L, Ability.BONZO.cooldownMillis(sequenceOf("§8Cooldown: §a190s")))
        assertEquals(360_000L, Ability.BONZO.cooldownMillis(sequenceOf("Cooldown: 0s")))
        assertEquals(30_000L, Ability.SPIRIT.cooldownMillis(emptySequence()))
    }

    @Test
    fun `dungeon tab level and solo bonus belong to the local mage only`() {
        val tab = sequenceOf("[123] Test2 (Mage L)", "[222] [MVP++] Test ♲ (Mage XLII)")
        assertEquals(46, MageReduction.percent(tab, "Test", false))
        assertEquals(71, MageReduction.percent(tab, "Test", true))
        assertEquals(0, MageReduction.percent(tab, "Tes", true))
        assertEquals(0, MageReduction.percent(sequenceOf("[200] Test (Healer L)"), "Test", false))
    }

    @Test
    fun `recent sound confirmation is specific to a single click and expires`() {
        val timers = CooldownTimers()
        timers.expect(Ability.GRAVITY_STORM, 100)
        assertTrue(timers.empty)
        assertFalse(timers.consumeClick(Ability.ICE_SPRAY, 160))
        assertTrue(timers.consumeClick(Ability.GRAVITY_STORM, 190))
        assertFalse(timers.consumeClick(Ability.GRAVITY_STORM, 210))
        timers.expect(Ability.ICE_SPRAY, 500)
        assertFalse(timers.consumeClick(Ability.ICE_SPRAY, 2_000))
    }

    @Test
    fun `repeated ragnarock messages never extend cooldown and fallback includes windup`() {
        val timers = CooldownTimers()
        timers.start(Ability.RAGNAROCK, 0, 20_000)
        timers.start(Ability.RAGNAROCK, 3_500, 20_000, 3_000)
        assertEquals(16_500L, timers.current(Ability.RAGNAROCK, 3_500)?.remaining(3_500))
        assertNull(timers.current(Ability.RAGNAROCK, 20_000))
        timers.start(Ability.RAGNAROCK, 30_000, 20_000, 3_000)
        assertEquals(17L, timers.current(Ability.RAGNAROCK, 30_000)?.seconds(30_000))
    }

    @Test
    fun `independent gyro timers round remaining time up and clear on world change`() {
        val timers = CooldownTimers()
        timers.start(Ability.GRAVITY_STORM, 1_000, 30_000)
        timers.start(Ability.CELLS_ALIGNMENT, 2_000, 10_000)
        val window = timers.current(Ability.CELLS_ALIGNMENT, 2_000)!!
        assertEquals(16, window.shadeHeight(2_000))
        assertEquals(8, window.shadeHeight(7_000))
        assertEquals(1L, window.seconds(11_999))
        assertEquals(0L, window.seconds(12_000))
        timers.expire(12_000)
        assertNull(timers.current(Ability.CELLS_ALIGNMENT, 12_000))
        assertEquals(19L, timers.current(Ability.GRAVITY_STORM, 12_000)?.seconds(12_000))
        timers.expect(Ability.ICE_SPRAY, 12_000)
        timers.reset()
        assertTrue(timers.empty)
        assertFalse(timers.consumeClick(Ability.ICE_SPRAY, 12_001))
    }
}
