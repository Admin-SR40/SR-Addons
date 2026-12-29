package com.sraddons.gui.rules

import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import java.util.Collections

/** Edits are made on a draft of immutable records. Only Save publishes it. */
internal abstract class RuleListScreen<T : Any>(
    private val parent: Screen?,
    title: Component,
    private val original: List<T>,
    private val labels: String = "sraddons.rules",
) : RuleScreen(title, 448) {
    private val rules = original.toMutableList()
    private val rows = mutableListOf<AbstractWidget>()
    private val capacity get() = ((height - 108) / 35).coerceAtLeast(1)
    private var page = 0
    private var query = ""
    private var status: Component? = null
    private lateinit var export: Button

    protected abstract fun name(rule: T): Component

    protected abstract fun description(rule: T): Component

    protected abstract fun enabled(rule: T): Boolean

    protected abstract fun toggle(rule: T): T

    protected abstract fun matches(
        rule: T,
        query: String,
    ): Boolean

    protected abstract fun editor(
        initial: T?,
        apply: (T) -> Unit,
    ): Screen

    protected abstract fun save(rules: List<T>): Boolean

    protected abstract fun encode(rules: List<T>): String

    protected abstract fun decode(text: String): List<T>

    private fun label(
        key: String,
        vararg args: Any,
    ) = Component.translatable("sraddons.rules.$key", *args)

    private fun local(key: String) = Component.translatable("$labels.$key")

    override fun init() {
        rows.clear()
        val input = addRenderableWidget(EditBox(font, left + 1, 26, span - 85, 18, local("search")))
        input.setMaxLength(512)
        input.setHint(local("search"))
        input.value = query
        input.setResponder {
            query = it
            page = 0
            refresh()
        }
        button(span - 80, 25, 80, label("new")) { edit(null) }
        val y = height - 26
        val w = (span - 12) / 4
        button(0, y, w, label("import"), ::paste).setTooltip(Tooltip.create(label("import.hint")))
        export = button(w + 4, y, w, label("export"), ::copyAll)
        export.setTooltip(Tooltip.create(label("export.hint")))
        button(2 * w + 8, y, w, CommonComponents.GUI_CANCEL, ::onClose)
        button(3 * w + 12, y, span - 3 * w - 12, label("save")) {
            if (rules == original || save(rules.toList())) {
                minecraft.gui.setScreen(parent)
            } else {
                feedback("save_error")
            }
        }
        renderRows()
    }

    private fun refresh() {
        status = null
        renderRows()
    }

    private fun feedback(
        key: String,
        success: Boolean = false,
    ) {
        status = label(key).withColor(if (success) 0x77FF88 else 0xFF7777)
        renderRows()
    }

    private fun centered(
        y: Int,
        text: Component,
        maxWidth: Int = span,
    ) {
        val widget = StringWidget(text, font)
        widget.setMaxWidth(maxWidth)
        widget.setPosition((width - widget.width) / 2, y)
        rows.add(addRenderableWidget(widget))
    }

    private fun renderRows() {
        rows.forEach(::removeWidget)
        rows.clear()
        val term = query.trim()
        val indices = rules.indices.filter { term.isEmpty() || matches(rules[it], term) }
        val last = (indices.size - 1).coerceAtLeast(0) / capacity
        page = page.coerceIn(0, last)
        val start = page * capacity
        val count = if (term.isEmpty()) "${rules.size}" else "${indices.size}/${rules.size}"
        val dirty = if (rules == original) "" else " *"
        centered(9, title.copy().append(" ($count)$dirty"))
        export.active = rules.isNotEmpty()
        if (indices.isEmpty()) {
            centered(height / 2 - 6, (if (rules.isEmpty()) local("empty") else label("no_results")).withColor(0xCCCCCC))
        }
        for (pos in start until minOf(start + capacity, indices.size)) {
            val index = indices[pos]
            val item = rules[index]
            val y = 51 + (pos - start) * 35
            val on = enabled(item)
            val switch = if (on) label("on").withColor(0x77FF88) else label("off").withColor(0xBBBBBB)
            rowButton(0, y, 36, switch, label("toggle")) {
                rules[index] = toggle(item)
                refresh()
            }
            val title = Component.literal("${index + 1}. ").append(name(item))
            val info = description(item)
            rowButton(39, y, span - 157, title, label("edit_hint", name(item)).append("\n").append(info)) {
                edit(index)
            }
            rowButton(span - 115, y, 20, Component.literal("▲"), label("up")) {
                move(index, indices[pos - 1], pos - 1)
            }.active = pos > 0
            rowButton(span - 93, y, 20, Component.literal("▼"), label("down")) {
                move(index, indices[pos + 1], pos + 1)
            }.active = pos < indices.lastIndex
            rowButton(span - 71, y, 47, label("copy"), label("copy_hint")) { edit(index, duplicate = true) }
            rowButton(span - 22, y, 22, Component.literal("×").withColor(0xFF8888), label("delete")) {
                confirm(label("delete"), label("delete_confirm", name(item))) {
                    rules.removeAt(index)
                }
            }
            centered(y + 21, info.copy().withColor(if (on) 0xCCCCCC else 0x888888))
        }
        val y = height - 50
        if (last > 0) {
            rowButton(0, y, 35, Component.literal("◀"), label("prev")) {
                page--
                refresh()
            }.active = page > 0
            rowButton(span - 35, y, 35, Component.literal("▶"), label("next")) {
                page++
                refresh()
            }.active = page < last
        }
        val footer = if (last > 0) Component.literal("${page + 1} / ${last + 1}") else local("priority")
        centered(y + 5, status ?: footer.withColor(0xCCCCCC), if (last > 0) span - 76 else span)
    }

    private fun rowButton(
        x: Int,
        y: Int,
        w: Int,
        text: Component,
        hint: Component,
        action: () -> Unit,
    ) = button(x, y, w, text, action).also {
        it.setTooltip(Tooltip.create(hint))
        rows.add(it)
    }

    private fun move(
        from: Int,
        to: Int,
        position: Int,
    ) {
        // While filtering, keep every hidden rule in its original slot.
        Collections.swap(rules, from, to)
        page = position / capacity
        refresh()
    }

    private fun edit(
        index: Int?,
        duplicate: Boolean = false,
    ) {
        status = null
        minecraft.gui.setScreen(
            editor(index?.let(rules::get)) { item ->
                val target =
                    when {
                        index == null -> rules.size
                        duplicate -> index + 1
                        else -> index
                    }
                if (index == null || duplicate) rules.add(target, item) else rules[target] = item
                if (index == null || !matches(item, query.trim())) query = ""
                page = (0 until target).count { matches(rules[it], query.trim()) } / capacity
            },
        )
    }

    private fun copyAll() {
        try {
            val text = encode(rules)
            minecraft.keyboardHandler.clipboard = text
            val copied = minecraft.keyboardHandler.clipboard == text
            feedback(if (copied) "copied" else "copy_error", copied)
        } catch (_: Exception) {
            feedback("copy_error")
        }
    }

    private fun paste() {
        val incoming =
            try {
                decode(minecraft.keyboardHandler.clipboard)
            } catch (_: Exception) {
                feedback("invalid")
                return
            }
        confirm(label("import"), label("import_confirm", incoming.size)) {
            query = ""
            page = rules.size / capacity
            rules.addAll(incoming)
        }
    }

    private fun confirm(
        heading: Component,
        details: Component,
        onConfirm: () -> Unit,
    ) {
        minecraft.gui.setScreen(
            ConfirmScreen(
                { accepted ->
                    if (accepted) {
                        status = null
                        onConfirm()
                    }
                    minecraft.gui.setScreen(this)
                },
                heading,
                details,
            ),
        )
    }

    override fun onClose() {
        if (rules == original) {
            minecraft.gui.setScreen(parent)
        } else {
            minecraft.gui.setScreen(
                ConfirmScreen(
                    { discard -> minecraft.gui.setScreen(if (discard) parent else this) },
                    label("discard"),
                    label("discard_hint"),
                ),
            )
        }
    }
}
