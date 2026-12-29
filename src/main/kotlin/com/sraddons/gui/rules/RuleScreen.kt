package com.sraddons.gui.rules

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/** Shared frame for the rule list and its editors. Keep colored previews readable over the world. */
internal abstract class RuleScreen(
    title: Component,
    private val maxWidth: Int,
) : Screen(title) {
    protected val span get() = minOf(maxWidth, width - 12)
    protected val left get() = (width - span) / 2
    protected open val top get() = 0

    protected fun button(
        x: Int,
        y: Int,
        w: Int,
        text: Component,
        action: () -> Unit,
    ) = addRenderableWidget(Button.builder(text) { action() }.bounds(left + x, top + y, w, 20).build())

    override fun extractBackground(
        graphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        delta: Float,
    ) {
        super.extractBackground(graphics, mouseX, mouseY, delta)
        val margin = (top - 6).coerceAtLeast(0)
        graphics.fill(left - 6, margin, left + span + 6, height - margin, 0x990C0D12.toInt())
    }
}
