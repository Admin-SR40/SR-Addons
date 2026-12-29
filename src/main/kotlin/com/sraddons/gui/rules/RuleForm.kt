package com.sraddons.gui.rules

import com.sraddons.config.KeywordMatchMode
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.CycleButton
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

internal fun modeLabel(mode: KeywordMatchMode) = Component.translatable("sraddons.rules.edit.mode.${mode.name.lowercase()}")

internal abstract class RuleForm(
    private val parent: Screen,
    title: Component,
) : RuleScreen(title, 308) {
    override val top get() = (height - 228) / 2

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun setInitialFocus() {
        setInitialFocus(children().firstOrNull { it is EditBox } ?: return)
    }

    protected fun label(
        x: Int,
        y: Int,
        w: Int,
        text: Component,
    ) = addRenderableWidget(StringWidget(left + x, top + y, w, 12, text, font).setMaxWidth(w))

    protected fun input(
        x: Int,
        y: Int,
        w: Int,
        name: Component,
        text: String,
        limit: Int,
    ) = addRenderableWidget(EditBox(font, left + x + 1, top + y + 1, w - 2, 18, name)).apply {
        // Never cut off a longer legacy entry just by opening and saving it.
        setMaxLength(maxOf(limit, text.length))
        value = text
    }

    protected fun toggle(
        y: Int,
        w: Int,
        name: Component,
        value: Boolean,
        action: (Boolean) -> Unit,
    ) = addRenderableWidget(CycleButton.onOffBuilder(value).create(left, top + y, w, 20, name) { _, next -> action(next) })

    protected fun <T> choices(
        y: Int,
        values: List<T>,
        selected: () -> T,
        label: (T) -> Component,
        select: (T) -> Unit,
    ) {
        val widgets = mutableListOf<Button>()
        val step = (span + 4) / values.size

        fun refresh() {
            widgets.forEachIndexed { i, widget ->
                val value = values[i]
                val text = label(value)
                widget.message = if (value == selected()) Component.literal("▶ ").append(text).withColor(0x55FF55) else text
            }
        }
        values.forEachIndexed { i, value ->
            widgets.add(
                button(i * step, y, step - 4, Component.empty()) {
                    select(value)
                    refresh()
                },
            )
        }
        refresh()
    }
}
