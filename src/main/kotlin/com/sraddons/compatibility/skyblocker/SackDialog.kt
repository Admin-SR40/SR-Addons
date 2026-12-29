package com.sraddons.compatibility.skyblocker

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

// COMPAT HEAD (SkyBlocker)
internal class SackDialog(
    private val width: Int,
    private val height: Int,
    private val stack: ItemStack,
    private val request: SackRequest,
    private val close: (String?) -> Unit,
) {
    private val font = Minecraft.getInstance().font
    private val name = Language.getInstance().getVisualOrder(font.substrByWidth(stack.hoverName, 140))
    private val left = (width - 178) / 2
    private val top = (height - 96) / 2
    private val buttons = mutableListOf<Button>()
    private val amount = EditBox(font, left + 31, top + 47, 88, 18, Component.translatable("sraddons.recipe.amount"))
    private val submit = button(122, 46, 48, Component.translatable("sraddons.recipe.take")) { submit() }
    private var selecting = false

    init {
        button(152, 2, 18, Component.literal("×")) { close(null) }
        for ((index, delta) in listOf(1, 10, 100, 1000).withIndex()) {
            val x = 8 + index * 41
            button(x, 24, 39, Component.literal("+$delta")) { step(delta) }
            button(x, 68, 39, Component.literal("-$delta")) { step(-delta) }
        }
        amount.setResponder { text ->
            val valid = SackRequest.parse(text) != null
            submit.active = valid
            amount.setTextColor(if (valid) -1 else 0xFFFF5555.toInt())
        }
        amount.value = request.amount.toString()
        amount.isFocused = true
        amount.setHighlightPos(0)
    }

    private fun button(
        x: Int,
        y: Int,
        w: Int,
        text: Component,
        action: () -> Unit,
    ): Button =
        Button
            .builder(text) { action() }
            .bounds(left + x, top + y, w, 20)
            .build()
            .also { buttons.add(it) }

    private fun step(delta: Int) {
        amount.value = SackRequest.step(amount.value, delta).toString()
    }

    private fun submit() {
        request.command(amount.value)?.let(close)
    }

    fun key(event: KeyEvent) {
        when (event.key) {
            InputConstants.KEY_ESCAPE -> close(null)
            InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> submit()
            else -> amount.keyPressed(event)
        }
    }

    fun type(event: CharacterEvent) {
        amount.charTyped(event)
    }

    fun click(event: MouseButtonEvent) {
        if (event.x < left || event.x >= left + 178 || event.y < top || event.y >= top + 96) {
            close(null)
            return
        }
        selecting = amount.mouseClicked(event, false)
        if (selecting) return
        for (button in buttons) {
            if (button.mouseClicked(event, false)) return
        }
    }

    fun drag(
        event: MouseButtonEvent,
        dx: Double,
        dy: Double,
    ) {
        if (selecting) amount.mouseDragged(event, dx, dy)
    }

    fun render(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        delta: Float,
    ) {
        graphics.nextStratum()
        graphics.fill(0, 0, width, height, 0x88000000.toInt())
        graphics.fill(left, top, left + 178, top + 96, 0xFF1B1B20.toInt())
        graphics.outline(left, top, 178, 96, 0xFF95959B.toInt())
        graphics.text(font, name, left + 8, top + 8, -1)
        graphics.fakeItem(stack, left + 10, top + 48)
        amount.extractRenderState(graphics, x, y, delta)
        buttons.forEach { it.extractRenderState(graphics, x, y, delta) }
    }
}
// COMPAT END (SkyBlocker)
