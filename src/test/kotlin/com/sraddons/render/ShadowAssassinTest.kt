package com.sraddons.render

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShadowAssassinTest {
    @Test
    fun `profile name works without a star or a visible name stand`() {
        assertTrue(MobLabels.isShadowAssassinProfile("Shadow Assassin"))
        assertTrue(MobLabels.isShadowAssassinProfile("§cShadow Assassin§r"))
        assertFalse(MobLabels.isShadowAssassinProfile("Shadow_Assassin"))
        assertFalse(MobLabels.isShadowAssassinProfile("ShadowAssassin"))
    }

    @Test
    fun `recognizes only a complete assassin label not equipment or player text`() {
        assertTrue(MobLabels.isShadowAssassinLabel("Shadow Assassin"))
        assertTrue(MobLabels.isShadowAssassinLabel("§7[Lv100] §cShadow Assassin §a1.2M/2M❤"))
        assertTrue(MobLabels.isShadowAssassinLabel("[Lv100] ✯ Shadow Assassin 850k/1M\uE010"))
        assertFalse(MobLabels.isShadowAssassinLabel("Shadow Assassin Chestplate"))
        assertFalse(MobLabels.isStarred("✯ Shadow Assassin Helmet"))
        assertFalse(MobLabels.isShadowAssassinLabel("Alex's Shadow Assassin"))
    }
}
