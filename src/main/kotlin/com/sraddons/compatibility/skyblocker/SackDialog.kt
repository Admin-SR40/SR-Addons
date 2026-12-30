package com.sraddons.compatibility.skyblocker

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.core.component.DataComponents
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

// COMPAT HEAD (SkyBlocker)
internal class SackDialog(
    private val width: Int,
    private val height: Int,
    private val stack: ItemStack,
    private val request: SackRequest,
    private val batch: RecipeBatch?,
    private val close: (String?) -> Unit,
) {
    private val font = Minecraft.getInstance().font
    private val name = Language.getInstance().getVisualOrder(font.substrByWidth(stack.hoverName, 170))
    private val left = (width - 212) / 2
    private val extra = if (batch == null) 0 else 80
    private val panelHeight = 110 + extra
    private val top = (height - panelHeight) / 2
    private val buttons = mutableListOf<Button>()
    private val amount = input(31, 47 + extra, 112, "amount")
    private val crafts = batch?.let { input(108, 25, 74, "crafts") }
    private val submit = button(148, 46 + extra, 56, label("take")) { submit() }
    private var focused = amount
    private var enterHeld: Int? = null
    private var selecting = false
    private var owned = if (batch != null) inventoryCount() else 0
    private var plan: RecipeBatch.Amounts? = null
    private var preview = Component.empty()
    private var usingMissing = false

    init {
        button(186, 2, 18, Component.literal("×")) { close(null) }
        for ((index, delta) in listOf(1, 10, 100, 1000).withIndex()) {
            val x = 8 + index * 50
            button(x, 24 + extra, 46, Component.literal("+$delta")) { step(amount, delta) }
            button(x, 68 + extra, 46, Component.literal("-$delta")) { step(amount, -delta) }
        }
        amount.setResponder {
            usingMissing = false
            validate()
        }
        if (crafts != null && batch != null) {
            button(86, 24, 19, Component.literal("-")) { step(crafts, -1) }
            button(185, 24, 19, Component.literal("+")) { step(crafts, 1) }
            button(8, 80, 76, label("missing")) { plan?.let { fill(it.missing, true) } }
            button(88, 80, 72, label("total")) { plan?.let { fill(it.required) } }
            button(164, 80, 40, Component.literal("64")) { fill(64) }
            crafts.setResponder { refreshPlan() }
            crafts.value = batch.crafts.toString()
        } else {
            amount.value = request.amount.toString()
        }
        focus(amount)
    }

    private fun label(key: String) = Component.translatable("sraddons.recipe.$key")

    private fun input(
        x: Int,
        y: Int,
        w: Int,
        key: String,
    ) = EditBox(font, left + x, top + y, w, 18, label(key)).apply {
        // Keep an overlong paste invalid instead of evaluating a truncated prefix.
        setMaxLength(SackRequest.MAX_INPUT_LENGTH + 1)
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

    private fun inventoryCount(): Int {
        val player = Minecraft.getInstance().player ?: return 0
        val items = player.inventory.nonEquipmentItems
        return items.sumOf { item ->
            val id = item.get(DataComponents.CUSTOM_DATA)?.copyTag()?.getStringOr("id", "")
            if (!item.isEmpty && id != null && request.matches(id)) item.count else 0
        }
    }

    private fun refreshPlan() {
        if (crafts == null || batch == null) return
        plan = SackRequest.parse(crafts.value)?.let { batch.plan(it, request.amount, owned) }
        crafts.setTextColor(if (plan == null) 0xFFFF5555.toInt() else -1)
        amount.value = plan?.missing?.toString().orEmpty()
        usingMissing = true
    }

    private fun validate() {
        val count = SackRequest.parse(amount.value)
        val ready = batch == null || plan != null
        val enough = plan?.missing == 0 && amount.value == "0"
        submit.active = ready && count != null
        amount.setTextColor(if (submit.active || enough) -1 else 0xFFFF5555.toInt())
        preview =
            when {
                !ready -> label("invalid_crafts").withColor(0xFF5555)
                enough -> label("enough").withColor(0x55FF55)
                count == null -> label("invalid_amount").withColor(0xFF5555)
                else -> Component.literal("= $count").withColor(0x55FFFF)
            }
    }

    private fun focus(field: EditBox) {
        if (focused !== field) releaseFocus()
        focused = field
        if (!focused.isFocused) focused.isFocused = true
        focused.moveCursorToEnd(false)
        focused.setHighlightPos(0)
    }

    fun releaseFocus() {
        focused.isFocused = false
    }

    private fun fill(
        count: Int,
        missing: Boolean = false,
    ) {
        amount.value = count.toString()
        usingMissing = missing
        focus(amount)
    }

    private fun step(
        field: EditBox,
        delta: Int,
    ) {
        field.value = SackRequest.step(field.value, delta).toString()
        focus(field)
    }

    private fun submit() {
        if (!submit.active) return
        // A delayed inventory update may have changed the suggested amount.
        // Show the new deficit for confirmation instead of taking a stale quantity.
        if (usingMissing && batch != null) {
            val latest = inventoryCount()
            if (latest != owned) {
                owned = latest
                refreshPlan()
                focus(amount)
                return
            }
        }
        request.command(amount.value)?.let(close)
    }

    fun key(event: KeyEvent) {
        when (event.key) {
            InputConstants.KEY_ESCAPE -> {
                close(null)
            }

            InputConstants.KEY_TAB -> {
                if (crafts != null) focus(if (focused === amount) crafts else amount)
            }

            InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                // Holding Enter while leaving the craft field must not also confirm a withdrawal.
                if (enterHeld != null) return
                enterHeld = event.key
                if (focused === amount) submit() else focus(amount)
            }

            else -> {
                focused.keyPressed(event)
            }
        }
    }

    fun release(event: KeyEvent) {
        if (enterHeld == event.key) enterHeld = null
    }

    fun type(event: CharacterEvent) {
        focused.charTyped(event)
    }

    fun click(event: MouseButtonEvent) {
        if (event.x < left || event.x >= left + 212 || event.y < top || event.y >= top + panelHeight) {
            close(null)
            return
        }
        selecting = false
        val field =
            when {
                amount.isMouseOver(event.x, event.y) -> amount
                crafts?.isMouseOver(event.x, event.y) == true -> crafts
                else -> null
            }
        if (field != null) {
            if (focused !== field) focus(field)
            selecting = field.mouseClicked(event, false)
            return
        }
        for (button in buttons) {
            if (button.mouseClicked(event, false)) return
        }
    }

    fun drag(
        event: MouseButtonEvent,
        dx: Double,
        dy: Double,
    ) {
        if (selecting) focused.mouseDragged(event, dx, dy)
    }

    private fun stat(
        graphics: GuiGraphicsExtractor,
        key: String,
        value: Int?,
        x: Int,
        y: Int,
        color: Int = 0xFFFFFFFF.toInt(),
    ) {
        val text = value?.toString() ?: "-"
        graphics.text(font, label(key), left + x, top + y, 0xFFAAAAAA.toInt())
        graphics.text(font, text, left + x + 94 - font.width(text), top + y, color)
    }

    fun render(
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        delta: Float,
    ) {
        graphics.nextStratum()
        graphics.fill(0, 0, width, height, 0x88000000.toInt())
        graphics.fill(left, top, left + 212, top + panelHeight, 0xFF1B1B20.toInt())
        graphics.outline(left, top, 212, panelHeight, 0xFF95959B.toInt())
        graphics.text(font, name, left + 8, top + 8, -1)
        if (crafts != null) {
            graphics.text(font, label("crafts"), left + 8, top + 30, -1)
            crafts.extractRenderState(graphics, x, y, delta)
            stat(graphics, "output", plan?.output, 8, 50)
            stat(graphics, "required", plan?.required, 110, 50)
            stat(graphics, "owned", owned, 8, 65)
            stat(graphics, "short", plan?.missing, 110, 65, if (plan?.missing == 0) 0xFF55FF55.toInt() else 0xFFFFAA00.toInt())
        }
        graphics.fakeItem(stack, left + 10, top + 48 + extra)
        amount.extractRenderState(graphics, x, y, delta)
        buttons.forEach { it.extractRenderState(graphics, x, y, delta) }
        graphics.text(font, preview, left + 8, top + 94 + extra, -1)
        val example = "64*8   1.5k"
        graphics.text(font, example, left + 204 - font.width(example), top + 94 + extra, 0xFFAAAAAA.toInt())
    }
}
// COMPAT END (SkyBlocker)
