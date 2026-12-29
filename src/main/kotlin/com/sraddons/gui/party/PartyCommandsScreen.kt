package com.sraddons.gui.party

import com.sraddons.config.SRConfig
import com.sraddons.feature.partycommands.commands.Commands
import com.sraddons.gui.rules.RuleScreen
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component

private fun label(
    key: String,
    vararg args: Any,
) = Component.translatable("sraddons.gui.pc.manage.$key", *args)

internal class PartyCommandsScreen(
    private val parent: Screen,
) : RuleScreen(Component.translatable("sraddons.gui.pc.manage"), 448) {
    private val options =
        partyCommandOptions(Commands.commands.associate { it.name to it.aliases.toList() }) {
            Component.translatable(it).string
        }
    private val groups = listOf("all") + options.map { it.group }.distinct()
    private val config = SRConfig.settings.partyCommands
    private val prefix = config.prefix.ifBlank { "!" }
    private val original = config.disabledCommands.toSet()
    private val disabled = original.toMutableSet()
    private val rows = mutableListOf<AbstractWidget>()
    private var query = ""
    private var enabledOnly = false
    private var group = "all"
    private var page = 0
    private val capacity get() = ((height - 124) / 23).coerceAtLeast(1)

    override fun init() {
        rows.clear()
        val input = addRenderableWidget(EditBox(font, left + 1, 24, span - 101, 18, label("search")))
        input.setMaxLength(128)
        input.setHint(label("search"))
        input.value = query
        input.setResponder {
            query = it
            refilter()
        }
        refresh()
    }

    override fun setInitialFocus() {
        setInitialFocus(children().firstOrNull { it is EditBox } ?: return)
    }

    private fun refilter() {
        page = 0
        refresh()
    }

    private fun control(
        x: Int,
        y: Int,
        w: Int,
        text: Component,
        tooltip: Component? = null,
        action: () -> Unit,
    ) = button(x, y, w, text, action).also {
        if (tooltip != null) it.setTooltip(Tooltip.create(tooltip))
        rows.add(it)
    }

    private fun text(
        y: Int,
        value: Component,
        maxWidth: Int = span,
        x: Int? = null,
    ) {
        val widget = StringWidget(value, font).setMaxWidth(maxWidth)
        widget.setPosition(x ?: (width - widget.width) / 2, y)
        rows.add(addRenderableWidget(widget))
    }

    private fun filters() {
        val mode = if (enabledOnly) label("enabled").withColor(0x77FF88) else label("any")
        control(span - 96, 23, 96, mode, label("filter_hint")) {
            enabledOnly = !enabledOnly
            refilter()
        }
        groups.forEachIndexed { i, key ->
            val x = (span + 2) * i / groups.size
            val w = (span + 2) * (i + 1) / groups.size - x - 2
            val name = label("group.$key")
            val hint = if (key == "all") name else Component.translatable("sraddons.gui.pc.group.$key")
            control(x, 47, w, if (key == group) name.withColor(0x77FF88) else name, hint) {
                group = key
                refilter()
            }
        }
    }

    private fun refresh(saveError: Boolean = false) {
        rows.forEach(::removeWidget)
        rows.clear()
        filters()
        val matches = options.matchingCommands(group, query, prefix, enabledOnly, disabled)
        val last = (matches.size - 1).coerceAtLeast(0) / capacity
        page = page.coerceIn(0, last)
        val dirty = if (disabled == original) "" else " *"
        text(8, title.copy().append(" (${matches.size}/${options.size})$dirty"))
        if (matches.isEmpty()) text(height / 2, label("empty").withColor(0xCCCCCC))
        val start = page * capacity
        for (i in start until minOf(start + capacity, matches.size)) {
            row(73 + (i - start) * 23, matches[i])
        }
        val y = height - 50
        control(0, y, 32, Component.literal("◀"), Component.translatable("sraddons.rules.prev")) {
            page--
            refresh()
        }.active = page > 0
        control(span - 32, y, 32, Component.literal("▶"), Component.translatable("sraddons.rules.next")) {
            page++
            refresh()
        }.active = page < last
        val enabledCount = matches.count { it.enabled(disabled) }
        val status =
            if (saveError) {
                Component.translatable("sraddons.rules.save_error").withColor(0xFF7777)
            } else {
                label("status", page + 1, last + 1, enabledCount, matches.size).withColor(0xCCCCCC)
            }
        text(y + 6, status, span - 70)
        val w = (span - 12) / 4
        val bottom = height - 26
        val hint = label("batch_hint")
        control(0, bottom, w, label("enable", matches.size), hint) {
            matches.forEach { it.setEnabled(disabled, true) }
            refresh()
        }.active = enabledCount < matches.size
        control(w + 4, bottom, w, label("disable", matches.size), hint) {
            matches.forEach { it.setEnabled(disabled, false) }
            refresh()
        }.active = enabledCount > 0
        control(2 * w + 8, bottom, w, CommonComponents.GUI_CANCEL, action = ::onClose)
        control(3 * w + 12, bottom, span - 3 * w - 12, Component.translatable("sraddons.rules.save")) {
            if (disabled == original || SRConfig.savePartyCommands(disabled.toSet())) {
                minecraft.gui.setScreen(parent)
            } else {
                refresh(saveError = true)
            }
        }
    }

    private fun row(
        y: Int,
        option: PartyCommandOption,
    ) {
        val enabled = option.enabled(disabled)
        val state =
            if (enabled) {
                Component.translatable("sraddons.rules.on").withColor(0x77FF88)
            } else {
                Component.translatable("sraddons.rules.off").withColor(0xBBBBBB)
            }
        val commands = option.commands.joinToString("  ") { prefix + it }
        val hint = Component.literal(commands).append("\n").append(option.description)
        val toggle = {
            option.setEnabled(disabled, !enabled)
            refresh()
        }
        control(0, y, 38, state, hint, toggle)
        val nameWidth = (span * 2 / 5).coerceAtMost(160)
        val name = Component.literal(commands).withColor(if (enabled) 0xFFFFFF else 0x999999)
        control(41, y, nameWidth, name, hint, toggle)
        val description = Component.literal(option.description).withColor(if (enabled) 0xDDDDDD else 0x999999)
        text(y + 6, description, span - nameWidth - 47, left + nameWidth + 47)
    }

    override fun onClose() {
        if (disabled == original) {
            minecraft.gui.setScreen(parent)
            return
        }
        minecraft.gui.setScreen(
            ConfirmScreen(
                { discard -> minecraft.gui.setScreen(if (discard) parent else this) },
                Component.translatable("sraddons.rules.discard"),
                Component.translatable("sraddons.rules.discard_hint"),
            ),
        )
    }
}
