package com.sraddons.feature.helper

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RagnarockCastTest {
    @Test
    fun `only the two Hypixel howl identifiers qualify`() {
        assertTrue(RagnarockCast.isHowl("hypixel_skyblock:mob.wolf_howl1"))
        assertTrue(RagnarockCast.isHowl("hypixel_skyblock:mob.wolf_howl2"))
        assertFalse(RagnarockCast.isHowl("minecraft:entity.wolf.howl"))
        assertFalse(RagnarockCast.isHowl("hypixel_skyblock:mob.wolf_howl10"))
    }

    @Test
    fun `read base lore value and report one strength gain for a pair of sounds`() {
        val cast = RagnarockCast()
        val strength = RagnarockCast.readStrength("§7Strength: §c+509 §e(+120)")
        assertEquals(763, cast.finish(100, strength, true)?.gained)
        assertNull(cast.finish(150, strength, true))
        assertEquals(1234.0, RagnarockCast.readStrength(" Strength: +1,234"))
        assertNull(RagnarockCast.readStrength("Gain 1.5x this weapon's Strength for 10s."))
    }

    @Test
    fun `action bar completion needs a recent windup and consumes it once`() {
        val cast = RagnarockCast()
        assertNull(cast.finish(0))
        cast.begin(100, 458.0)
        assertEquals(687, cast.finish(3100)?.gained)
        assertNull(cast.finish(3200, 458.0, true))
        assertNull(cast.finish(7500))
        cast.begin(22000, 458.0)
        assertNull(cast.finish(29000))
    }

    @Test
    fun `keep fractional strength until the final gain and forget an expired windup`() {
        val cast = RagnarockCast()
        cast.begin(0, RagnarockCast.readStrength("Strength: +458.8"))
        cast.begin(500, null)
        assertEquals(688, cast.finish(3000)?.gained)
        cast.begin(25000, 509.0)
        cast.begin(55000, null)
        assertNull(cast.finish(58000)?.gained)
    }

    @Test
    fun `a cancellation discards captured strength and quoted party text cannot cancel`() {
        val cast = RagnarockCast()
        val text = "Ragnarock was cancelled due to taking damage!"
        assertTrue(RagnarockCast.isCancellation("§c$text"))
        assertFalse(RagnarockCast.isCancellation("Party > Alex: $text"))
        cast.begin(0, 509.0)
        cast.cancel(2000)
        assertNull(cast.finish(2100, 509.0, true))
        assertNull(cast.finish(4900))
    }
}
