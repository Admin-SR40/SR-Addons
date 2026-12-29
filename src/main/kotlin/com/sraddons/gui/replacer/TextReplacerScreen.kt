package com.sraddons.gui.replacer

import com.sraddons.feature.helper.ReplacementEditor
import com.sraddons.feature.helper.ReplacementValue
import com.sraddons.feature.helper.TextReplacement
import com.sraddons.feature.helper.TextReplacer
import com.sraddons.gui.rules.RuleScreen
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

internal fun replacerText(key: String) = Component.translatable("sraddons.replacer.$key")

internal class TextReplacerScreen(
    private val parent: Screen?,
) : RuleScreen(replacerText("title"), 448),
    ReplacementEditor {
    private val original: List<TextReplacement> = TextReplacer.rules()
    private val rules: MutableList<TextReplacement> = original.toMutableList()
    private val rows = mutableListOf<AbstractWidget>()
    private val capacity get() = ((height - 108) / 35).coerceAtLeast(1)
    private var query = ""
    private var page = 0
    private var failed = false

    private fun label(
        key: String,
        vararg args: Any,
    ) = Component.translatable("sraddons.rules.$key", *args)

    override fun init() {
        rows.clear()
        val search = addRenderableWidget(EditBox(font, left + 1, 26, span - 85, 18, replacerText("search")))
        search.setHint(replacerText("search"))
        search.setMaxLength(512)
        search.value = query
        search.setResponder {
            query = it
            page = 0
            renderRows()
        }
        button(span - 80, 25, 80, label("new")) { edit(null) }
        val half = (span - 4) / 2
        button(0, height - 26, half, CommonComponents.GUI_CANCEL, ::onClose)
        button(half + 4, height - 26, half, label("save")) {
            if (rules == original || TextReplacer.saveRules(original, rules)) {
                minecraft.gui.setScreen(parent)
            } else {
                failed = true
                renderRows()
            }
        }
        renderRows()
    }

    private fun visible(): List<Int> = rules.indices.filter { rules[it].matches(query) }.sortedByDescending { rules[it].source.length }

    private fun centered(
        y: Int,
        text: Component,
        limit: Int = span,
    ) {
        val widget = StringWidget(text, font).setMaxWidth(limit)
        widget.setPosition((width - widget.width) / 2, y)
        rows.add(addRenderableWidget(widget))
    }

    private fun renderRows() {
        rows.forEach(::removeWidget)
        rows.clear()
        val indices = visible()
        val last = indices.lastIndex.coerceAtLeast(0) / capacity
        page = page.coerceIn(0, last)
        val count = if (query.isEmpty()) rules.size.toString() else "${indices.size}/${rules.size}"
        val dirty = if (rules == original) "" else " *"
        centered(9, title.copy().append(" ($count)$dirty"))
        if (indices.isEmpty()) {
            centered(height / 2 - 6, if (rules.isEmpty()) replacerText("empty") else label("no_results"))
        }
        indices.drop(page * capacity).take(capacity).forEachIndexed { pos, index ->
            val item = rules[index]
            val source = Component.literal(item.source)
            val y = 51 + pos * 35
            val result = if (item.value.isEmpty()) replacerText("hidden") else ReplacementValue.parse(item.value).preview()
            val editButton = button(0, y, span - 74, source) { edit(index) }
            editButton.setTooltip(Tooltip.create(label("edit_hint", source).append("\n").append(result)))
            rows.add(editButton)
            val copy = button(span - 71, y, 47, label("copy")) { edit(index, duplicate = true) }
            copy.setTooltip(Tooltip.create(label("copy_hint")))
            rows.add(copy)
            val delete =
                button(span - 22, y, 22, Component.literal("×").withColor(0xFF8888)) {
                    confirm(label("delete"), label("delete_confirm", source)) {
                        rules.removeAt(index)
                        this
                    }
                }
            delete.setTooltip(Tooltip.create(label("delete")))
            rows.add(delete)
            centered(y + 22, Component.literal("→ ").withColor(0xAAAAAA).append(result))
        }
        val y = height - 50
        if (last > 0) {
            val prev =
                button(0, y, 35, Component.literal("◀")) {
                    page--
                    renderRows()
                }
            prev.active = page > 0
            prev.setTooltip(Tooltip.create(label("prev")))
            rows.add(prev)
            val next =
                button(span - 35, y, 35, Component.literal("▶")) {
                    page++
                    renderRows()
                }
            next.active = page < last
            next.setTooltip(Tooltip.create(label("next")))
            rows.add(next)
        }
        val hint =
            when {
                failed -> replacerText("save_error").withColor(0xFF7777)
                last > 0 -> Component.literal("${page + 1} / ${last + 1}")
                else -> replacerText("priority").withColor(0xCCCCCC)
            }
        centered(y + 5, hint, if (last > 0) span - 76 else span)
    }

    private fun edit(
        index: Int?,
        duplicate: Boolean = false,
    ) {
        val existing = index?.let(rules::get)
        val reserved = rules.mapTo(mutableSetOf()) { it.source }
        if (!duplicate && existing != null) reserved.remove(existing.source)
        minecraft.gui.setScreen(
            ReplacementRuleScreen(this, existing, reserved) { rule ->
                val target =
                    when {
                        index == null -> rules.size
                        duplicate -> index + 1
                        else -> index
                    }
                if (duplicate || index == null) rules.add(target, rule) else rules[target] = rule
                if (!rule.matches(query)) query = ""
                page = visible().indexOf(target) / capacity
                failed = false
            },
        )
    }

    private fun confirm(
        title: Component,
        detail: Component,
        accept: () -> Screen?,
    ) {
        minecraft.gui.setScreen(
            object :
                ConfirmScreen(
                    { accepted -> minecraft.gui.setScreen(if (accepted) accept() else this@TextReplacerScreen) },
                    title,
                    detail,
                ),
                ReplacementEditor {},
        )
    }

    override fun onClose() {
        if (rules == original) {
            minecraft.gui.setScreen(parent)
        } else {
            confirm(label("discard"), label("discard_hint")) { parent }
        }
    }
}
