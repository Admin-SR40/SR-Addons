package com.sraddons.feature.quickswap

import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner
import org.joml.Vector2i
import kotlin.test.Test
import kotlin.test.assertEquals

class SwapTooltipTest {
    private val vanilla = DefaultTooltipPositioner.INSTANCE

    @Test
    fun `long hotbar tooltip slides past the inventory target without changing scroll origin`() {
        val hotbar = ScreenRectangle(219, 234, 18, 18)
        val target = ScreenRectangle(237, 212, 18, 18)
        val tooltip = SwapTooltip(vanilla, listOf(target, hotbar))
        val position = tooltip.positionTooltip(552, 355, 230, 242, 246, 374)
        assertEquals(Vector2i(260, -22), position)
    }

    @Test
    fun `inventory tooltip on the left clears the hotbar outline`() {
        val source = ScreenRectangle(345, 212, 18, 18)
        val hotbar = ScreenRectangle(327, 234, 18, 18)
        val tooltip = SwapTooltip(vanilla, listOf(source, hotbar))
        assertEquals(Vector2i(76, 200), tooltip.positionTooltip(552, 355, 355, 212, 246, 90))
    }

    @Test
    fun `all highlighted candidates are protected and a blocked side can flip`() {
        val slots = listOf(219, 255, 345).map { ScreenRectangle(it, 210, 18, 18) }
        val tooltip = SwapTooltip(vanilla, slots)
        assertEquals(Vector2i(14, 203), tooltip.positionTooltip(552, 355, 226, 215, 200, 90))
    }

    @Test
    fun `narrow screen can use vertical space without clipping an oversized tooltip`() {
        val tooltip = SwapTooltip(vanilla, listOf(ScreenRectangle(150, 130, 18, 18), ScreenRectangle(168, 152, 18, 18)))
        assertEquals(Vector2i(4, 35), tooltip.positionTooltip(320, 240, 157, 137, 220, 90))
        assertEquals(vanilla.positionTooltip(320, 240, 157, 137, 220, 300), tooltip.positionTooltip(320, 240, 157, 137, 220, 300))
    }

    @Test
    fun `unobstructed and unrelated tooltips keep the original position`() {
        val tooltip = SwapTooltip(vanilla, listOf(ScreenRectangle(219, 234, 18, 18), ScreenRectangle(237, 190, 18, 18)))
        assertEquals(Vector2i(242, 230), tooltip.positionTooltip(552, 355, 230, 242, 150, 30))
        assertEquals(Vector2i(212, 198), tooltip.positionTooltip(552, 355, 200, 210, 150, 90))
    }
}
